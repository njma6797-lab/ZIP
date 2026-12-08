require("dotenv").config();
const fs = require("fs");
const path = require("path");
const { execSync } = require("child_process");
const express = require("express");
const cors = require("cors");
const helmet = require("helmet");
const rateLimit = require("express-rate-limit");
const multer = require("multer");
const { v4: uuidv4 } = require("uuid");
const { Pool } = require("pg");

const { safeExtractZip } = require("./security/zipValidator");
const { runExpoBuild } = require("./engine/expoRunner");
const { runGradleBuild } = require("./engine/gradleRunner");

const PORT = Number(process.env.PORT || 4000);
const MAX_UPLOAD_MB = Number(process.env.MAX_UPLOAD_MB || 250);
const BUILD_TIMEOUT_MS = Number(process.env.BUILD_TIMEOUT_MS || 1800000);
const MAX_CONCURRENT_BUILDS = Number(process.env.MAX_CONCURRENT_BUILDS || 2);
const TEMP_TTL_MS = Number(process.env.TEMP_TTL_MS || 3600000);
const ARTIFACT_DIR = path.resolve(process.env.ARTIFACT_DIR || "./storage/artifacts");
const WORKSPACE_ROOT = path.resolve(process.env.WORKSPACE_ROOT || "/tmp/negm-builds");
const BUILDER_API_KEY = process.env.BUILDER_API_KEY || "";

fs.mkdirSync(ARTIFACT_DIR, { recursive: true });
fs.mkdirSync(WORKSPACE_ROOT, { recursive: true });

const uploadDir = path.join(WORKSPACE_ROOT, "_uploads");
fs.mkdirSync(uploadDir, { recursive: true });

const upload = multer({
  dest: uploadDir,
  limits: { fileSize: MAX_UPLOAD_MB * 1024 * 1024 },
});

const pool = process.env.DATABASE_URL
  ? new Pool({ connectionString: process.env.DATABASE_URL })
  : null;

const buildsStore = new Map();
const buildQueue = [];
let activeCount = 0;

function checkToolAvailable(cmd) {
  try {
    execSync(`command -v ${cmd}`, { stdio: "ignore" });
    return true;
  } catch {
    return false;
  }
}

async function persistBuild(record) {
  buildsStore.set(record.buildId, record);
  if (!pool) return;
  try {
    await pool.query(
      `INSERT INTO builds (
        build_id, app_name, package_id, version_name, version_code,
        project_type, output_format, build_profile, status, stage, progress,
        logs, error_message, failed_stage, failed_file, apk_file_name,
        apk_size_bytes, apk_sha256, duration_ms
      ) VALUES ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10,$11,$12::jsonb,$13,$14,$15,$16,$17,$18,$19)
      ON CONFLICT (build_id) DO UPDATE SET
        status = EXCLUDED.status,
        stage = EXCLUDED.stage,
        progress = EXCLUDED.progress,
        logs = EXCLUDED.logs,
        error_message = EXCLUDED.error_message,
        failed_stage = EXCLUDED.failed_stage,
        failed_file = EXCLUDED.failed_file,
        apk_file_name = EXCLUDED.apk_file_name,
        apk_size_bytes = EXCLUDED.apk_size_bytes,
        apk_sha256 = EXCLUDED.apk_sha256,
        duration_ms = EXCLUDED.duration_ms,
        updated_at = NOW()`,
      [
        record.buildId,
        record.appName,
        record.packageId,
        record.versionName,
        record.versionCode,
        record.projectType,
        record.outputFormat,
        record.buildProfile,
        record.status,
        record.stage,
        record.progress,
        JSON.stringify(record.logs),
        record.errorMessage,
        record.failedStage,
        record.failedFile,
        record.apkFileName,
        record.apkSizeBytes,
        record.apkSha256,
        record.durationMs,
      ]
    );
  } catch (err) {
    console.error("PG persist error:", err.message);
  }
}

function scheduleCleanup(workspaceDir, zipPath, keystorePath) {
  setTimeout(() => {
    fs.rmSync(workspaceDir, { recursive: true, force: true });
    if (zipPath) fs.rmSync(zipPath, { force: true });
    if (keystorePath) fs.rmSync(keystorePath, { force: true });
  }, Math.min(TEMP_TTL_MS, 60000));
}

async function processNextInQueue() {
  if (activeCount >= MAX_CONCURRENT_BUILDS || buildQueue.length === 0) return;
  const job = buildQueue.shift();
  activeCount++;

  const startedAt = Date.now();
  const record = buildsStore.get(job.buildId);
  const workspaceDir = path.join(WORKSPACE_ROOT, job.buildId);

  const update = (stage, progress, logLine) => {
    if (stage) record.stage = stage;
    if (typeof progress === "number") record.progress = progress;
    if (logLine) {
      record.logs.push(`[${new Date().toISOString().slice(11, 19)}] ${logLine}`);
      if (record.logs.length > 200) record.logs = record.logs.slice(-200);
    }
    record.durationMs = Date.now() - startedAt;
    persistBuild(record);
  };

  try {
    record.status = "RUNNING";
    update("EXTRACTING", 20, "فك ضغط المشروع داخل بيئة بناء معزولة مع فحص ZIP Slip...");
    const projectDir = safeExtractZip(job.zipPath, workspaceDir);

    update("INSPECTING", 32, `اكتشاف بنية المشروع (${job.projectType})...`);
    const ext = job.outputFormat === "aab" ? "aab" : "apk";
    const safeFileName = `${job.appName.replace(/[^a-zA-Z0-9._-]/g, "_")}-${job.versionName}.${ext}`;
    const artifactOutPath = path.join(ARTIFACT_DIR, `${job.buildId}.${ext}`);

    const result =
      job.projectType === "EXPO"
        ? await runExpoBuild(job, projectDir, artifactOutPath, BUILD_TIMEOUT_MS, update)
        : await runGradleBuild(job, projectDir, artifactOutPath, BUILD_TIMEOUT_MS, update);

    record.status = "SUCCEEDED";
    record.stage = "SUCCEEDED";
    record.progress = 100;
    record.apkFileName = safeFileName;
    record.apkSizeBytes = result.sizeBytes;
    record.apkSha256 = result.sha256;
    record.apkUrl = `/api/builds/${job.buildId}/download`;
    record.durationMs = Date.now() - startedAt;
    update("SUCCEEDED", 100, `تم إنتاج الملف بنجاح (${result.sizeBytes} bytes)`);
  } catch (err) {
    record.status = "FAILED";
    record.stage = "FAILED";
    record.errorMessage = err.message || "خطأ غير متوقع أثناء البناء";
    record.failedStage = err.failedStage || record.stage;
    record.failedFile = err.failedFile || null;
    record.durationMs = Date.now() - startedAt;
    update("FAILED", record.progress, `فشل البناء: ${record.errorMessage}`);
  } finally {
    activeCount--;
    scheduleCleanup(workspaceDir, job.zipPath, job.keystorePath);
    processNextInQueue();
  }
}

const app = express();
app.use(helmet());
app.use(cors());
app.use(express.json());
app.use("/api/", rateLimit({ windowMs: 60 * 1000, max: 120 }));

function authGuard(req, res, next) {
  if (!BUILDER_API_KEY) return next();
  if (req.header("X-Builder-Api-Key") !== BUILDER_API_KEY) {
    return res.status(401).json({ error: "مفتاح API غير صالح." });
  }
  return next();
}

app.get("/api/health", (req, res) => {
  res.json({
    ok: true,
    service: "NEGM APK BUILDER ENGINE",
    version: "1.0.0",
    engineMode: process.env.EXPO_TOKEN ? "EAS_AND_LOCAL_GRADLE" : "FREE_ZERO_KEY_PREBUILD_AND_GRADLE",
    easAvailable: checkToolAvailable("npx"),
    gradleAvailable: checkToolAvailable("gradle") || fs.existsSync("/opt/gradle/bin/gradle"),
    activeJobs: activeCount,
    queuedJobs: buildQueue.length,
  });
});

app.post(
  "/api/builds",
  authGuard,
  upload.fields([
    { name: "projectZip", maxCount: 1 },
    { name: "keystoreFile", maxCount: 1 },
  ]),
  async (req, res) => {
    const zipFile = req.files?.projectZip?.[0];
    if (!zipFile) {
      return res.status(400).json({ error: "ملف ZIP للمشروع مطلوب." });
    }
    const keystoreFile = req.files?.keystoreFile?.[0];
    const buildId = uuidv4();
    const record = {
      buildId,
      status: "QUEUED",
      stage: "RECEIVING",
      progress: 8,
      queuePosition: buildQueue.length + 1,
      appName: req.body.appName || "NEGMApp",
      packageId: req.body.packageId || "com.negm.app",
      versionName: req.body.versionName || "1.0.0",
      versionCode: Number(req.body.versionCode || 1),
      projectType: req.body.projectType || "EXPO",
      outputFormat: req.body.outputFormat || "apk",
      buildProfile: req.body.buildProfile || "preview",
      logs: [`[${new Date().toISOString().slice(11, 19)}] تم استلام المشروع: ${zipFile.originalname}`],
      errorMessage: null,
      failedStage: null,
      failedFile: null,
      apkUrl: null,
      apkFileName: null,
      apkSizeBytes: 0,
      apkSha256: null,
      durationMs: 0,
    };

    await persistBuild(record);
    buildQueue.push({
      buildId,
      zipPath: zipFile.path,
      keystorePath: keystoreFile ? keystoreFile.path : null,
      keystorePassword: req.header("X-Keystore-Password") || null,
      keystoreAlias: req.body.keystoreAlias || null,
      expoToken: req.header("X-Expo-Token") || null,
      appName: record.appName,
      packageId: record.packageId,
      versionName: record.versionName,
      versionCode: record.versionCode,
      projectType: record.projectType,
      outputFormat: record.outputFormat,
      buildProfile: record.buildProfile,
    });

    processNextInQueue();
    res.status(202).json({
      buildId,
      status: record.status,
      stage: record.stage,
      queuePosition: record.queuePosition,
      message: "تم إدراج المشروع في طابور البناء المعزول.",
    });
  }
);

app.get("/api/builds/:buildId", authGuard, (req, res) => {
  const record = buildsStore.get(req.params.buildId);
  if (!record) return res.status(404).json({ error: "عملية البناء غير موجودة." });
  res.json(record);
});

app.get("/api/builds/:buildId/download", authGuard, (req, res) => {
  const record = buildsStore.get(req.params.buildId);
  if (!record || record.status !== "SUCCEEDED") {
    return res.status(404).json({ error: "ملف البناء غير جاهز أو فشل." });
  }
  const ext = record.outputFormat === "aab" ? "aab" : "apk";
  const filePath = path.join(ARTIFACT_DIR, `${record.buildId}.${ext}`);
  if (!fs.existsSync(filePath)) {
    return res.status(404).json({ error: "الملف النهائي غير موجود على الخادم." });
  }
  res.download(filePath, record.apkFileName || `app.${ext}`);
});

app.listen(PORT, () => {
  console.log(`NEGM APK BUILDER Engine listening on port ${PORT}`);
});

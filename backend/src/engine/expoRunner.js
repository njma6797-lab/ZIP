const fs = require("fs");
const path = require("path");
const https = require("https");
const http = require("http");
const { runCommand, verifyRealApk } = require("./processUtils");
const { runGradleBuild } = require("./gradleRunner");

function downloadFile(url, destPath) {
  return new Promise((resolve, reject) => {
    const client = url.startsWith("https") ? https : http;
    client
      .get(url, (res) => {
        if (res.statusCode >= 300 && res.statusCode < 400 && res.headers.location) {
          return downloadFile(res.headers.location, destPath).then(resolve).catch(reject);
        }
        if (res.statusCode !== 200) {
          return reject(new Error(`فشل تحميل APK من EAS (${res.statusCode})`));
        }
        const out = fs.createWriteStream(destPath);
        res.pipe(out);
        out.on("finish", () => out.close(() => resolve(destPath)));
        out.on("error", reject);
      })
      .on("error", reject);
  });
}

async function runExpoBuild(job, projectDir, artifactOutPath, timeoutMs, update) {
  const pkgPath = path.join(projectDir, "package.json");
  if (!fs.existsSync(pkgPath)) {
    const err = new Error("ملف package.json مفقود في مشروع Expo.");
    err.failedStage = "INSPECTING";
    err.failedFile = "package.json";
    throw err;
  }

  const appJsonPath = path.join(projectDir, "app.json");
  if (fs.existsSync(appJsonPath)) {
    const appJson = JSON.parse(fs.readFileSync(appJsonPath, "utf8"));
    const root = appJson.expo || appJson;
    if (job.appName) root.name = job.appName;
    if (job.versionName) root.version = job.versionName;
    root.android = root.android || {};
    if (job.packageId) root.android.package = job.packageId;
    if (job.versionCode) root.android.versionCode = Number(job.versionCode);
    fs.writeFileSync(appJsonPath, JSON.stringify(appJson, null, 2));
  }

  const easJsonPath = path.join(projectDir, "eas.json");
  const profileName = job.buildProfile || "preview";
  const expoToken = (job.expoToken || process.env.EXPO_TOKEN || "").trim();

  const env = {
    ...process.env,
    CI: "1",
    ...(expoToken ? { EXPO_TOKEN: expoToken } : {}),
  };

  update("INSTALLING_DEPS", 42, "تثبيت مكتبات المشروع...");
  const installArgs = fs.existsSync(path.join(projectDir, "package-lock.json"))
    ? ["ci", "--ignore-scripts"]
    : ["install", "--ignore-scripts"];
  await runCommand("npm", installArgs, projectDir, env, timeoutMs, (l) => update(null, null, l));

  if (fs.existsSync(path.join(projectDir, "tsconfig.json"))) {
    update("INSPECTING", 50, "فحص TypeScript...");
    await runCommand("npx", ["tsc", "--noEmit"], projectDir, env, timeoutMs, (l) =>
      update(null, null, l)
    );
  }

  // Free Zero-API-Key Path: Expo Prebuild + Local Gradle Build (no EXPO_TOKEN required!)
  if (!expoToken) {
    update(
      "PREPARING_ANDROID",
      58,
      "توليد مشروع Android الأصلي محلياً (Expo Prebuild مجاني بدون API Key)..."
    );
    await runCommand(
      "npx",
      ["expo", "prebuild", "--platform", "android", "--no-install"],
      projectDir,
      env,
      timeoutMs,
      (line) => update("PREPARING_ANDROID", 64, line)
    );
    return await runGradleBuild(job, projectDir, artifactOutPath, timeoutMs, update);
  }

  // Optional EAS Cloud Build Path when user provides EXPO_TOKEN
  let easJson = fs.existsSync(easJsonPath)
    ? JSON.parse(fs.readFileSync(easJsonPath, "utf8"))
    : { cli: { version: ">= 12.0.0" }, build: {} };
  easJson.build = easJson.build || {};
  easJson.build[profileName] = {
    ...(easJson.build[profileName] || {}),
    android: {
      ...((easJson.build[profileName] && easJson.build[profileName].android) || {}),
      buildType: job.outputFormat === "aab" ? "app-bundle" : "apk",
    },
  };
  fs.writeFileSync(easJsonPath, JSON.stringify(easJson, null, 2));

  update("PREPARING_ANDROID", 64, `إطلاق EAS Build (${profileName})...`)
  const hasEasProjectId =
    fs.existsSync(appJsonPath) &&
    (() => {
      try {
        const parsedApp = JSON.parse(fs.readFileSync(appJsonPath, "utf8"));
        const r = parsedApp.expo || parsedApp;
        return Boolean(r?.extra?.eas?.projectId);
      } catch {
        return false;
      }
    })();

  if (!hasEasProjectId) {
    try {
      await runCommand("npx", ["eas-cli", "init", "--non-interactive", "--force"], projectDir, env, timeoutMs, (line) =>
        update("PREPARING_ANDROID", 66, line)
      );
    } catch (initErr) {
      update("PREPARING_ANDROID", 66, `تنبيه EAS init: ${initErr.message}`);
    }
  }

  const easLines = [];
  await runCommand(
    "npx",
    ["eas-cli", "build", "--platform", "android", "--profile", profileName, "--non-interactive", "--json"],
    projectDir,
    env,
    timeoutMs,
    (line) => {
      easLines.push(line);
      update("COMPILING", 78, line);
    }
  );

  const parsed = JSON.parse(easLines.join("\n"));
  const buildObj = Array.isArray(parsed) ? parsed[0] : parsed;
  const remoteArtifactUrl = buildObj?.artifacts?.buildUrl;
  if (!remoteArtifactUrl) {
    const err = new Error("لم يرجع EAS Build رابط ملف APK/AAB النهائي.");
    err.failedStage = "PACKAGING_APK";
    err.failedFile = "eas.json";
    throw err;
  }

  update("PACKAGING_APK", 90, "تحميل الملف النهائي من خوادم EAS...");
  await downloadFile(remoteArtifactUrl, artifactOutPath);

  update("VERIFYING_APK", 96, "التحقق من سلامة وبصمة الملف النهائي...");
  return verifyRealApk(artifactOutPath, job.outputFormat);
}

module.exports = { runExpoBuild };

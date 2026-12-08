const fs = require("fs");
const path = require("path");
const { runCommand, verifyRealApk } = require("./processUtils");

function findBuildArtifact(projectDir, outputFormat) {
  const ext = outputFormat === "aab" ? ".aab" : ".apk";
  const results = [];
  function walk(dir) {
    for (const entry of fs.readdirSync(dir, { withFileTypes: true })) {
      const full = path.join(dir, entry.name);
      if (entry.isDirectory()) walk(full);
      else if (entry.name.endsWith(ext) && !entry.name.includes("unaligned")) {
        results.push(full);
      }
    }
  }
  const outputsDir = path.join(projectDir, "app", "build", "outputs");
  if (fs.existsSync(outputsDir)) walk(outputsDir);
  return results[0] || null;
}

async function runGradleBuild(job, projectDir, artifactOutPath, timeoutMs, update) {
  const gradleRoot = fs.existsSync(path.join(projectDir, "android", "settings.gradle")) ||
    fs.existsSync(path.join(projectDir, "android", "settings.gradle.kts"))
    ? path.join(projectDir, "android")
    : projectDir;

  const hasBuildGradle =
    fs.existsSync(path.join(gradleRoot, "build.gradle")) ||
    fs.existsSync(path.join(gradleRoot, "build.gradle.kts"));
  if (!hasBuildGradle) {
    const err = new Error("ملف build.gradle غير موجود في جذر مشروع Android.");
    err.failedStage = "INSPECTING";
    err.failedFile = "build.gradle";
    throw err;
  }

  update("PREPARING_ANDROID", 60, "تجهيز بيئة Gradle و Android SDK...");
  const task =
    job.outputFormat === "aab"
      ? job.buildProfile === "development"
        ? ":app:bundleDebug"
        : ":app:bundleRelease"
      : job.buildProfile === "development"
        ? ":app:assembleDebug"
        : ":app:assembleRelease";

  const gradleArgs = [task, "--no-daemon"];
  if (job.keystorePath && job.keystorePassword && job.keystoreAlias) {
    gradleArgs.push(
      `-Pandroid.injected.signing.store.file=${job.keystorePath}`,
      `-Pandroid.injected.signing.store.password=${job.keystorePassword}`,
      `-Pandroid.injected.signing.key.alias=${job.keystoreAlias}`,
      `-Pandroid.injected.signing.key.password=${job.keystorePassword}`
    );
  }

  const gradlewPath = path.join(gradleRoot, "gradlew");
  const cmd = fs.existsSync(gradlewPath) ? (fs.chmodSync(gradlewPath, 0o755), gradlewPath) : "gradle";

  update("COMPILING", 75, `تشغيل Gradle: ${task}`);
  await runCommand(cmd, gradleArgs, gradleRoot, { ...process.env }, timeoutMs, (line) => {
    update("COMPILING", 82, line);
  });

  update("PACKAGING_APK", 90, "البحث عن حزمة APK/AAB الناتجة...");
  const builtFile = findBuildArtifact(gradleRoot, job.outputFormat);
  if (!builtFile) {
    const err = new Error("اكتمل Gradle ولكن لم يتم العثور على ملف APK/AAB في مجلد outputs.");
    err.failedStage = "PACKAGING_APK";
    err.failedFile = "app/build/outputs";
    throw err;
  }

  fs.copyFileSync(builtFile, artifactOutPath);
  update("VERIFYING_APK", 96, "التحقق من التوقيع والترويسة وبصمة SHA-256...");
  return verifyRealApk(artifactOutPath, job.outputFormat);
}

module.exports = { runGradleBuild };

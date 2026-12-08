const fs = require("fs");
const path = require("path");
const crypto = require("crypto");
const { spawn } = require("child_process");
const AdmZip = require("adm-zip");

function runCommand(cmd, args, cwd, env, timeoutMs, onLog) {
  return new Promise((resolve, reject) => {
    const child = spawn(cmd, args, { cwd, env, shell: false });
    let killedByTimeout = false;

    const timer = setTimeout(() => {
      killedByTimeout = true;
      child.kill("SIGKILL");
      reject(new Error(`انتهت مهلة تنفيذ الأمر (${Math.round(timeoutMs / 1000)}s): ${cmd}`));
    }, timeoutMs);

    const handleChunk = (chunk) => {
      const lines = chunk.toString("utf8").split(/\r?\n/).filter(Boolean);
      for (const line of lines) onLog(line);
    };

    child.stdout.on("data", handleChunk);
    child.stderr.on("data", handleChunk);
    child.on("error", (err) => {
      clearTimeout(timer);
      reject(err);
    });
    child.on("close", (code) => {
      clearTimeout(timer);
      if (killedByTimeout) return;
      if (code === 0) resolve();
      else reject(new Error(`فشل الأمر ${cmd} برمز خروج ${code}`));
    });
  });
}

function verifyRealApk(filePath, expectedFormat) {
  if (!fs.existsSync(filePath)) {
    throw new Error("ملف النتيجة غير موجود على القرص.");
  }
  const stats = fs.statSync(filePath);
  if (stats.size < 4096) {
    throw new Error("حجم ملف البناء الناتج أصغر من المتوقع وغير صالح.");
  }
  const fd = fs.openSync(filePath, "r");
  const header = Buffer.alloc(4);
  fs.readSync(fd, header, 0, 4, 0);
  fs.closeSync(fd);
  if (header[0] !== 0x50 || header[1] !== 0x4b || header[2] !== 0x03 || header[3] !== 0x04) {
    throw new Error("ترويسة PK غير صالحة — الملف الناتج ليس أرشيف APK/AAB حقيقياً.");
  }
  const zip = new AdmZip(filePath);
  const entries = zip.getEntries().map((e) => e.entryName);
  if (expectedFormat === "apk" && !entries.includes("AndroidManifest.xml")) {
    throw new Error("ملف APK لا يحتوي على AndroidManifest.xml.");
  }
  const hash = crypto.createHash("sha256");
  hash.update(fs.readFileSync(filePath));
  return {
    sizeBytes: stats.size,
    sha256: hash.digest("hex"),
  };
}

module.exports = { runCommand, verifyRealApk };

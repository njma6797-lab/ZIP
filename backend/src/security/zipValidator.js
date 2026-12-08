const fs = require("fs");
const path = require("path");
const AdmZip = require("adm-zip");

const MAX_ENTRIES = 15000;
const MAX_UNCOMPRESSED_BYTES = 600 * 1024 * 1024;
const BLOCKED_EXTENSIONS = new Set([".exe", ".bat", ".cmd", ".ps1", ".vbs", ".dll", ".msi", ".scr"]);

function isUnsafeEntry(entryName) {
  if (!entryName || entryName.includes("\0")) return true;
  const norm = entryName.replace(/\\/g, "/");
  if (norm.startsWith("/") || /^[A-Za-z]:/.test(norm)) return true;
  return norm.split("/").includes("..");
}

function safeExtractZip(zipPath, targetDir) {
  const zip = new AdmZip(zipPath);
  const entries = zip.getEntries();

  if (entries.length === 0) {
    throw new Error("ملف ZIP فارغ ولا يحتوي على ملفات.");
  }
  if (entries.length > MAX_ENTRIES) {
    throw new Error(`عدد الملفات يتجاوز الحد المسموح (${MAX_ENTRIES}).`);
  }

  let totalSize = 0;
  for (const entry of entries) {
    if (isUnsafeEntry(entry.entryName)) {
      throw new Error(`تم حظر مسار غير آمن (ZIP Slip): ${entry.entryName}`);
    }
    const lower = entry.entryName.toLowerCase();
    for (const ext of BLOCKED_EXTENSIONS) {
      if (!entry.isDirectory && lower.endsWith(ext)) {
        throw new Error(`ملف غير مسموح به داخل المشروع: ${entry.entryName}`);
      }
    }
    totalSize += entry.header.size || 0;
    if (totalSize > MAX_UNCOMPRESSED_BYTES) {
      throw new Error("حجم المشروع بعد فك الضغط يتجاوز الحد الأقصى (600 MB).");
    }
  }

  const resolvedRoot = path.resolve(targetDir);
  fs.mkdirSync(resolvedRoot, { recursive: true });

  for (const entry of entries) {
    const destPath = path.resolve(resolvedRoot, entry.entryName);
    if (!destPath.startsWith(resolvedRoot + path.sep) && destPath !== resolvedRoot) {
      throw new Error(`محاولة خروج عن مجلد البناء المعزول: ${entry.entryName}`);
    }
    if (entry.isDirectory) {
      fs.mkdirSync(destPath, { recursive: true });
    } else {
      fs.mkdirSync(path.dirname(destPath), { recursive: true });
      fs.writeFileSync(destPath, entry.getData());
    }
  }

  // Unwrap single top-level directory if archive was zipped with a root folder
  const topItems = fs.readdirSync(resolvedRoot);
  if (topItems.length === 1) {
    const candidate = path.join(resolvedRoot, topItems[0]);
    if (
      fs.statSync(candidate).isDirectory() &&
      !["app", "src", "android", "ios"].includes(topItems[0].toLowerCase())
    ) {
      return candidate;
    }
  }
  return resolvedRoot;
}

module.exports = { safeExtractZip };

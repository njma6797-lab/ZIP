const test = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const os = require("node:os");
const path = require("node:path");
const AdmZip = require("adm-zip");

const { safeExtractZip } = require("../src/security/zipValidator");

test("safeExtractZip extracts valid Expo archive and strips single root folder", () => {
  const tmpDir = fs.mkdtempSync(path.join(os.tmpdir(), "negm-test-"));
  const zipPath = path.join(tmpDir, "demo.zip");
  const extractDir = path.join(tmpDir, "out");

  const zip = new AdmZip();
  zip.addFile("my-app/package.json", Buffer.from(JSON.stringify({ name: "demo", dependencies: { expo: "52.0.0" } })));
  zip.addFile("my-app/app.json", Buffer.from(JSON.stringify({ expo: { name: "Demo" } })));
  zip.writeZip(zipPath);

  const projectRoot = safeExtractZip(zipPath, extractDir);
  assert.equal(fs.existsSync(path.join(projectRoot, "package.json")), true);
  assert.equal(fs.existsSync(path.join(projectRoot, "app.json")), true);

  fs.rmSync(tmpDir, { recursive: true, force: true });
});

test("safeExtractZip blocks ZIP Slip path traversal", () => {
  const tmpDir = fs.mkdtempSync(path.join(os.tmpdir(), "negm-evil-"));
  const zipPath = path.join(tmpDir, "evil.zip");
  const extractDir = path.join(tmpDir, "out");

  const zip = new AdmZip();
  zip.addFile("placeholder.txt", Buffer.from("hacked"));
  zip.getEntries()[0].entryName = "../escape.txt";
  zip.writeZip(zipPath);

  assert.throws(() => safeExtractZip(zipPath, extractDir), /ZIP Slip/);
  fs.rmSync(tmpDir, { recursive: true, force: true });
});

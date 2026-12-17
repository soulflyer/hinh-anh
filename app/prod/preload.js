// Packaging copy of app/dev/preload.js. Keep the two files in sync.
const { contextBridge } = require("electron");
const fs = require("fs");
const os = require("os");

let homeDir = "";
try {
  homeDir = os.homedir();
} catch (_) {
  homeDir = "";
}

contextBridge.exposeInMainWorld("anhBridge", {
  homeDir,
  fileExists(path) {
    try {
      return typeof path === "string" && fs.existsSync(path);
    } catch (_) {
      return false;
    }
  },
});

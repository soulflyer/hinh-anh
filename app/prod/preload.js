// Packaging copy of app/dev/preload.js. Keep the two files in sync.
const { contextBridge } = require("electron");
const fs = require("fs");

contextBridge.exposeInMainWorld("anhBridge", {
  fileExists(path) {
    try {
      return typeof path === "string" && fs.existsSync(path);
    } catch (_) {
      return false;
    }
  },
});

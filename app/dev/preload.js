// Exposes only the filesystem info the renderer needs: the user's home
// directory for local photo paths, and whether a local photo copy exists.
//
// Keep this file small: it runs in the isolated preload world, where it has
// full Node access, and nothing else is exposed to the page.
// app/prod/preload.js is the packaging copy; keep them in sync.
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

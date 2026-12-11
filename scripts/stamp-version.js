const fs = require("fs");

const rawTag = String(process.argv[2] || process.env.CLEAN_VER || "2.3.5").trim().replace(/^v/i, "");
const parts = rawTag.split(".").map((n) => parseInt(n, 10) || 0);
const versionCode = (parts[0] || 2) * 10000 + (parts[1] || 0) * 100 + (parts[2] || 0);

if (fs.existsSync("config.xml")) {
  let xml = fs.readFileSync("config.xml", "utf8");
  xml = xml
    .replace(/version="[^"]+"/, `version="${rawTag}"`)
    .replace(/android-versionCode="[^"]+"/, `android-versionCode="${versionCode}"`);
  fs.writeFileSync("config.xml", xml, "utf8");
}

if (fs.existsSync("www/assets/js/config.js")) {
  let cfg = fs.readFileSync("www/assets/js/config.js", "utf8");
  cfg = cfg.replace(
    /const APP_VERSION = global\.DUITKU_APP_VERSION \|\| "[^"]+";/,
    `const APP_VERSION = global.DUITKU_APP_VERSION || "${rawTag}";`
  );
  fs.writeFileSync("www/assets/js/config.js", cfg, "utf8");
}

console.log(`Stamped APK version=${rawTag} (versionCode=${versionCode})`);

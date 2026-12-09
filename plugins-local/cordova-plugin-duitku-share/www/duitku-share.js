var exec = require("cordova/exec");

module.exports = {
  shareImage: function (options) {
    var opts = options || {};
    return new Promise(function (resolve, reject) {
      exec(
        resolve,
        reject,
        "DuitKuShare",
        "shareImage",
        [
          opts.base64Png || "",
          opts.caption || "",
          Boolean(opts.preferWhatsApp)
        ]
      );
    });
  },
  saveFile: function (options) {
    var opts = options || {};
    return new Promise(function (resolve, reject) {
      exec(
        resolve,
        reject,
        "DuitKuShare",
        "saveFile",
        [
          opts.base64Data || "",
          opts.fileName || ("DuitKu_" + Date.now() + ".dat"),
          opts.mimeType || "application/octet-stream"
        ]
      );
    });
  }
};

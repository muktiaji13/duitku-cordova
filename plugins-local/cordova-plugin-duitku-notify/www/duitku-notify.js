var exec = require("cordova/exec");

module.exports = {
  requestPermission: function () {
    return new Promise(function (resolve) {
      exec(
        function (res) { resolve(Boolean(res && res.granted !== false)); },
        function () { resolve(false); },
        "DuitKuNotify",
        "requestPermission",
        []
      );
    });
  },
  configureAuth: function (config) {
    return new Promise(function (resolve) {
      exec(
        function () { resolve(true); },
        function () { resolve(false); },
        "DuitKuNotify",
        "configureAuth",
        [config || {}]
      );
    });
  },
  clearAuth: function () {
    return new Promise(function (resolve) {
      exec(
        function () { resolve(true); },
        function () { resolve(false); },
        "DuitKuNotify",
        "clearAuth",
        []
      );
    });
  },
  show: function (options) {
    return new Promise(function (resolve) {
      exec(
        function (res) { resolve(res || { shown: true }); },
        function () { resolve({ shown: false }); },
        "DuitKuNotify",
        "show",
        [options || {}]
      );
    });
  },
  configureReminders: function (prefs) {
    return new Promise(function (resolve) {
      exec(
        function () { resolve(true); },
        function () { resolve(false); },
        "DuitKuNotify",
        "configureReminders",
        [prefs || {}]
      );
    });
  }
};

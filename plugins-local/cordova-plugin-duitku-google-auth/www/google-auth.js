var exec = require("cordova/exec");

module.exports = {
  signIn: function (webClientId) {
    return new Promise(function (resolve, reject) {
      exec(resolve, reject, "DuitKuGoogleAuth", "signIn", [webClientId || ""]);
    });
  },
  signOut: function () {
    return new Promise(function (resolve, reject) {
      exec(resolve, reject, "DuitKuGoogleAuth", "signOut", []);
    });
  }
};

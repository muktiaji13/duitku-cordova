package id.mukutist.duitku.googleauth;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.content.pm.SigningInfo;
import android.net.Uri;
import android.os.Build;

import com.google.android.gms.auth.api.signin.GoogleSignIn;
import com.google.android.gms.auth.api.signin.GoogleSignInAccount;
import com.google.android.gms.auth.api.signin.GoogleSignInClient;
import com.google.android.gms.auth.api.signin.GoogleSignInOptions;
import com.google.android.gms.common.api.ApiException;
import com.google.android.gms.tasks.Task;

import org.apache.cordova.CallbackContext;
import org.apache.cordova.CordovaPlugin;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.security.MessageDigest;

public class DuitKuGoogleAuthPlugin extends CordovaPlugin {
    private static final int RC_SIGN_IN = 9104;
    private CallbackContext pendingCallback;

    @Override
    public boolean execute(String action, JSONArray args, CallbackContext callbackContext) throws JSONException {
        if ("signIn".equals(action)) {
            final String webClientId = args.optString(0, "").trim();
            if (webClientId.isEmpty()) {
                JSONObject err = new JSONObject();
                err.put("code", -1);
                err.put("message", "GOOGLE_CLIENT_ID belum tersedia dari server.");
                callbackContext.error(err);
                return true;
            }
            this.pendingCallback = callbackContext;
            final Activity activity = cordova.getActivity();
            activity.runOnUiThread(() -> {
                try {
                    GoogleSignInOptions gso = new GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
                        .requestIdToken(webClientId)
                        .requestEmail()
                        .requestProfile()
                        .build();
                    GoogleSignInClient client = GoogleSignIn.getClient(activity, gso);
                    // Sign out cached picker state first so Android Account Picker popup always appears
                    client.signOut().addOnCompleteListener(activity, task -> {
                        Intent signInIntent = client.getSignInIntent();
                        cordova.startActivityForResult(DuitKuGoogleAuthPlugin.this, signInIntent, RC_SIGN_IN);
                    });
                } catch (Exception ex) {
                    try {
                        JSONObject err = new JSONObject();
                        err.put("code", -2);
                        err.put("message", ex.getMessage() != null ? ex.getMessage() : "Gagal membuka pemilih akun Google.");
                        callbackContext.error(err);
                    } catch (JSONException ignored) {
                        callbackContext.error("Gagal membuka pemilih akun Google.");
                    }
                    pendingCallback = null;
                }
            });
            return true;
        }

        if ("signOut".equals(action)) {
            final Activity activity = cordova.getActivity();
            activity.runOnUiThread(() -> {
                GoogleSignInOptions gso = new GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN).build();
                GoogleSignInClient client = GoogleSignIn.getClient(activity, gso);
                client.signOut().addOnCompleteListener(activity, task -> callbackContext.success());
            });
            return true;
        }

        return false;
    }

    @Override
    public void onRestoreStateForActivityResult(android.os.Bundle state, CallbackContext callbackContext) {
        this.pendingCallback = callbackContext;
    }

    @Override
    public void onActivityResult(int requestCode, int resultCode, Intent intent) {
        if (requestCode != RC_SIGN_IN || this.pendingCallback == null) {
            return;
        }
        CallbackContext cb = this.pendingCallback;
        this.pendingCallback = null;

        Task<GoogleSignInAccount> task = GoogleSignIn.getSignedInAccountFromIntent(intent);
        try {
            GoogleSignInAccount account = task.getResult(ApiException.class);
            JSONObject res = new JSONObject();
            res.put("idToken", account.getIdToken() != null ? account.getIdToken() : "");
            res.put("email", account.getEmail() != null ? account.getEmail() : "");
            res.put("displayName", account.getDisplayName() != null ? account.getDisplayName() : "");
            Uri photo = account.getPhotoUrl();
            res.put("photoUrl", photo != null ? photo.toString() : "");
            cb.success(res);
        } catch (ApiException e) {
            int code = e.getStatusCode();
            // IMPORTANT: Do NOT check resultCode == RESULT_CANCELED here because Google SignInHubActivity
            // also returns RESULT_CANCELED (0) on ApiException code 10 (SHA-1 mismatch)!
            boolean cancelled = (code == 12501 || code == 16);
            try {
                JSONObject err = new JSONObject();
                err.put("code", code);
                err.put("cancelled", cancelled);
                if (cancelled) {
                    err.put("message", "Pemilihan akun Google dibatalkan.");
                } else if (code == 10) {
                    String sha1 = getAppSignatureSha1();
                    try {
                        Activity act = cordova.getActivity();
                        ClipboardManager cm = (ClipboardManager) act.getSystemService(Context.CLIPBOARD_SERVICE);
                        if (cm != null && !sha1.isEmpty()) {
                            cm.setPrimaryClip(ClipData.newPlainText("DuitKu SHA-1", sha1));
                        }
                    } catch (Exception ignoredClip) {}
                    err.put("sha1", sha1);
                    err.put("message", "SHA-1 APK (" + sha1 + ") belum cocok di Google Cloud Console (otomatis disalin ke clipboard).");
                } else {
                    err.put("message", "Gagal masuk dengan Google (Kode " + code + ").");
                }
                cb.error(err);
            } catch (JSONException ignored) {
                cb.error("Gagal masuk dengan Google (Kode " + code + ").");
            }
        } catch (JSONException je) {
            cb.error("Gagal membaca respons akun Google.");
        }
    }

    private String getAppSignatureSha1() {
        try {
            Activity activity = cordova.getActivity();
            Signature[] sigs;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                PackageInfo info = activity.getPackageManager().getPackageInfo(
                    activity.getPackageName(),
                    PackageManager.GET_SIGNING_CERTIFICATES
                );
                SigningInfo signingInfo = info.signingInfo;
                if (signingInfo == null) return "";
                sigs = signingInfo.hasMultipleSigners()
                    ? signingInfo.getApkContentsSigners()
                    : signingInfo.getSigningCertificateHistory();
            } else {
                @SuppressWarnings("deprecation")
                PackageInfo info = activity.getPackageManager().getPackageInfo(
                    activity.getPackageName(),
                    PackageManager.GET_SIGNATURES
                );
                @SuppressWarnings("deprecation")
                Signature[] legacySigs = info.signatures;
                sigs = legacySigs;
            }
            if (sigs == null || sigs.length == 0) return "";
            MessageDigest md = MessageDigest.getInstance("SHA-1");
            byte[] digest = md.digest(sigs[0].toByteArray());
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < digest.length; i++) {
                if (i > 0) sb.append(':');
                sb.append(String.format("%02X", digest[i] & 0xFF));
            }
            return sb.toString();
        } catch (Exception ignored) {
            return "";
        }
    }
}

package id.mukutist.duitku.share;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.util.Base64;

import org.apache.cordova.CallbackContext;
import org.apache.cordova.CordovaPlugin;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;

public class DuitKuSharePlugin extends CordovaPlugin {
    private static final long TEMP_FILE_MAX_AGE_MS = 60L * 60L * 1000L; // 1 hour

    @Override
    public boolean execute(String action, JSONArray args, CallbackContext callbackContext) throws JSONException {
        if (!"shareImage".equals(action)) {
            return false;
        }

        final String rawBase64 = args.optString(0, "");
        final String caption = args.optString(1, "");
        final boolean preferWhatsApp = args.optBoolean(2, false);

        if (rawBase64 == null || rawBase64.trim().isEmpty()) {
            callbackContext.error("Data gambar kartu tidak ditemukan.");
            return true;
        }

        cordova.getThreadPool().execute(() -> {
            try {
                final Activity activity = cordova.getActivity();
                final Context context = activity.getApplicationContext();

                String cleanB64 = rawBase64.trim();
                int commaIdx = cleanB64.indexOf(',');
                if (cleanB64.startsWith("data:") && commaIdx >= 0) {
                    cleanB64 = cleanB64.substring(commaIdx + 1);
                }

                byte[] pngBytes = Base64.decode(cleanB64, Base64.DEFAULT);
                File shareDir = new File(context.getCacheDir(), "shared_stories");
                if (!shareDir.exists()) {
                    shareDir.mkdirs();
                }

                pruneStaleFiles(shareDir);

                File outFile = new File(shareDir, "duitku-card-" + System.currentTimeMillis() + ".png");
                try (FileOutputStream fos = new FileOutputStream(outFile)) {
                    fos.write(pngBytes);
                    fos.flush();
                }

                final String authority = context.getPackageName() + ".duitku.share.fileprovider";
                final Uri contentUri = DuitKuShareFileProvider.getUriForFile(context, authority, outFile);

                activity.runOnUiThread(() -> {
                    try {
                        String targetWaPkg = preferWhatsApp ? resolveInstalledWhatsApp(context.getPackageManager()) : null;
                        Intent sendIntent = buildImageSendIntent(contentUri, caption);

                        boolean launchedDirectWa = false;
                        if (targetWaPkg != null) {
                            try {
                                sendIntent.setPackage(targetWaPkg);
                                activity.startActivity(sendIntent);
                                launchedDirectWa = true;
                            } catch (ActivityNotFoundException ignored) {
                                launchedDirectWa = false;
                            }
                        }

                        if (!launchedDirectWa) {
                            Intent fallbackIntent = buildImageSendIntent(contentUri, caption);
                            Intent chooser = Intent.createChooser(fallbackIntent, "Bagikan Kartu DuitKu");
                            chooser.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                            activity.startActivity(chooser);
                        }

                        JSONObject res = new JSONObject();
                        res.put("shared", true);
                        res.put("directWhatsApp", launchedDirectWa);
                        callbackContext.success(res);
                    } catch (Exception uiEx) {
                        callbackContext.error(
                            uiEx.getMessage() != null ? uiEx.getMessage() : "Gagal membuka menu berbagi Android."
                        );
                    }
                });
            } catch (Exception ex) {
                callbackContext.error(
                    ex.getMessage() != null ? ex.getMessage() : "Gagal menyiapkan file gambar kartu."
                );
            }
        });

        return true;
    }

    private Intent buildImageSendIntent(Uri contentUri, String caption) {
        Intent intent = new Intent(Intent.ACTION_SEND);
        intent.setType("image/png");
        intent.putExtra(Intent.EXTRA_STREAM, contentUri);
        if (caption != null && !caption.trim().isEmpty()) {
            intent.putExtra(Intent.EXTRA_TEXT, caption.trim());
        }
        intent.setClipData(ClipData.newRawUri("DuitKu Card", contentUri));
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        return intent;
    }

    private String resolveInstalledWhatsApp(PackageManager pm) {
        for (String pkg : new String[]{"com.whatsapp", "com.whatsapp.w4b"}) {
            try {
                pm.getPackageInfo(pkg, 0);
                return pkg;
            } catch (PackageManager.NameNotFoundException ignored) {
            }
        }
        return null;
    }

    private void pruneStaleFiles(File dir) {
        File[] files = dir.listFiles();
        if (files == null) return;
        long cutoff = System.currentTimeMillis() - TEMP_FILE_MAX_AGE_MS;
        for (File f : files) {
            if (f.isFile() && f.lastModified() < cutoff) {
                //noinspection ResultOfMethodCallIgnored
                f.delete();
            }
        }
    }
}

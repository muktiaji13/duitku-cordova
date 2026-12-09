package id.mukutist.duitku.share;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.media.MediaScannerConnection;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;
import android.util.Base64;

import org.apache.cordova.CallbackContext;
import org.apache.cordova.CordovaPlugin;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;

public class DuitKuSharePlugin extends CordovaPlugin {
    private static final long TEMP_FILE_MAX_AGE_MS = 60L * 60L * 1000L; // 1 hour

    @Override
    public boolean execute(String action, JSONArray args, CallbackContext callbackContext) throws JSONException {
        if ("saveFile".equals(action)) {
            return executeSaveFile(args, callbackContext);
        }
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

                byte[] pngBytes = decodeBase64Payload(rawBase64);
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

    private boolean executeSaveFile(JSONArray args, CallbackContext callbackContext) {
        final String rawBase64 = args.optString(0, "");
        final String rawFileName = args.optString(1, "DuitKu_Export.csv");
        final String rawMimeType = args.optString(2, "application/octet-stream");

        if (rawBase64 == null || rawBase64.trim().isEmpty()) {
            callbackContext.error("Data file ekspor kosong.");
            return true;
        }

        cordova.getThreadPool().execute(() -> {
            try {
                final Activity activity = cordova.getActivity();
                final Context context = activity.getApplicationContext();
                final byte[] fileBytes = decodeBase64Payload(rawBase64);
                final String safeName = sanitizeFileName(rawFileName);
                final String mimeType = (rawMimeType == null || rawMimeType.trim().isEmpty())
                    ? "application/octet-stream"
                    : rawMimeType.trim();

                // Android 10 - 15+ (API 29+): Scoped Storage MediaStore.Downloads (0 permissions needed!)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    ContentResolver resolver = context.getContentResolver();
                    String finalName = safeName;
                    Uri itemUri = insertDownloadEntryQ(resolver, finalName, mimeType);
                    if (itemUri == null) {
                        finalName = appendTimestampToFileName(safeName);
                        itemUri = insertDownloadEntryQ(resolver, finalName, mimeType);
                    }
                    if (itemUri == null) {
                        throw new Exception("Gagal membuat entri file di folder Download Android.");
                    }

                    try (OutputStream os = resolver.openOutputStream(itemUri)) {
                        if (os == null) {
                            throw new Exception("Gagal membuka aliran tulis MediaStore Downloads.");
                        }
                        os.write(fileBytes);
                        os.flush();
                    }

                    ContentValues doneValues = new ContentValues();
                    doneValues.put(MediaStore.MediaColumns.IS_PENDING, 0);
                    resolver.update(itemUri, doneValues, null, null);

                    JSONObject res = new JSONObject();
                    res.put("saved", true);
                    res.put("fileName", finalName);
                    res.put("displayPath", "Download/DuitKu/" + finalName);
                    res.put("uri", itemUri.toString());
                    callbackContext.success(res);
                    return;
                }

                // Legacy Android 7.0 - 9.0 (API 24-28): Try public Downloads/DuitKu, fallback to app Download + Share Sheet
                try {
                    File pubDownloads = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
                    File duitkuDir = new File(pubDownloads, "DuitKu");
                    if (!duitkuDir.exists()) {
                        //noinspection ResultOfMethodCallIgnored
                        duitkuDir.mkdirs();
                    }
                    File targetFile = new File(duitkuDir, safeName);
                    if (targetFile.exists()) {
                        targetFile = new File(duitkuDir, appendTimestampToFileName(safeName));
                    }
                    try (FileOutputStream fos = new FileOutputStream(targetFile)) {
                        fos.write(fileBytes);
                        fos.flush();
                    }
                    MediaScannerConnection.scanFile(
                        context,
                        new String[]{targetFile.getAbsolutePath()},
                        new String[]{mimeType},
                        null
                    );
                    JSONObject res = new JSONObject();
                    res.put("saved", true);
                    res.put("fileName", targetFile.getName());
                    res.put("displayPath", "Download/DuitKu/" + targetFile.getName());
                    callbackContext.success(res);
                } catch (Exception legacyEx) {
                    File fallbackDir = new File(context.getCacheDir(), "exported_files");
                    if (!fallbackDir.exists()) {
                        //noinspection ResultOfMethodCallIgnored
                        fallbackDir.mkdirs();
                    }
                    pruneStaleFiles(fallbackDir);
                    final File fallbackFile = new File(fallbackDir, safeName);
                    try (FileOutputStream fos = new FileOutputStream(fallbackFile)) {
                        fos.write(fileBytes);
                        fos.flush();
                    }
                    final String authority = context.getPackageName() + ".duitku.share.fileprovider";
                    final Uri contentUri = DuitKuShareFileProvider.getUriForFile(context, authority, fallbackFile);

                    activity.runOnUiThread(() -> {
                        try {
                            Intent shareIntent = new Intent(Intent.ACTION_SEND);
                            shareIntent.setType(mimeType);
                            shareIntent.putExtra(Intent.EXTRA_STREAM, contentUri);
                            shareIntent.setClipData(ClipData.newRawUri(safeName, contentUri));
                            shareIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                            Intent chooser = Intent.createChooser(shareIntent, "Simpan File " + safeName);
                            chooser.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                            activity.startActivity(chooser);

                            JSONObject res = new JSONObject();
                            res.put("saved", true);
                            res.put("viaChooser", true);
                            res.put("fileName", safeName);
                            res.put("displayPath", safeName);
                            callbackContext.success(res);
                        } catch (Exception uiErr) {
                            callbackContext.error(
                                uiErr.getMessage() != null ? uiErr.getMessage() : "Gagal menyimpan file."
                            );
                        }
                    });
                }
            } catch (Exception ex) {
                callbackContext.error(
                    ex.getMessage() != null ? ex.getMessage() : "Gagal menyimpan file ke penyimpanan perangkat."
                );
            }
        });

        return true;
    }

    private Uri insertDownloadEntryQ(ContentResolver resolver, String fileName, String mimeType) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            return null;
        }
        try {
            ContentValues values = new ContentValues();
            values.put(MediaStore.MediaColumns.DISPLAY_NAME, fileName);
            values.put(MediaStore.MediaColumns.MIME_TYPE, mimeType);
            values.put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/DuitKu");
            values.put(MediaStore.MediaColumns.IS_PENDING, 1);
            return resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values);
        } catch (Exception ignored) {
            return null;
        }
    }

    private byte[] decodeBase64Payload(String rawBase64) {
        String cleanB64 = rawBase64.trim();
        int commaIdx = cleanB64.indexOf(',');
        if (cleanB64.startsWith("data:") && commaIdx >= 0) {
            cleanB64 = cleanB64.substring(commaIdx + 1);
        }
        return Base64.decode(cleanB64, Base64.DEFAULT);
    }

    private String sanitizeFileName(String rawName) {
        String cleaned = (rawName == null ? "" : rawName.trim())
            .replaceAll("[^a-zA-Z0-9._()-]", "_");
        if (cleaned.isEmpty() || ".".equals(cleaned) || "..".equals(cleaned)) {
            return "DuitKu_Export_" + System.currentTimeMillis() + ".dat";
        }
        return cleaned;
    }

    private String appendTimestampToFileName(String fileName) {
        int dot = fileName.lastIndexOf('.');
        String stamp = "_" + (System.currentTimeMillis() % 1000000L);
        if (dot > 0) {
            return fileName.substring(0, dot) + stamp + fileName.substring(dot);
        }
        return fileName + stamp;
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

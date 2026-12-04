package id.mukutist.duitku.notify;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.media.AudioAttributes;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;
import android.os.SystemClock;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Calendar;
import java.util.Random;

public final class DuitKuNotifyHelper {
    public static final String PREFS_NAME = "duitku_native_notify_v1";
    public static final String CHANNEL_ID = "duitku_heads_up_high_v3";
    public static final String ACTION_DAILY_REMINDER = "id.mukutist.duitku.ACTION_DAILY_REMINDER";
    public static final String ACTION_BG_POLL = "id.mukutist.duitku.ACTION_BG_POLL";

    private static final int REQ_MIDDAY = 41012;
    private static final int REQ_EVENING = 41021;
    private static final int REQ_BG_POLL = 41099;
    private static final Object SEEN_LOCK = new Object();

    private static final String[][] MIDDAY_POOL = new String[][] {
        { "Waktunya Istirahat Siang!", "Sudah makan siang atau ada transaksi pagi tadi? Yuk catat sebentar biar saldo tetap presisi." },
        { "Cek Dompet Tengah Hari", "Ada jajan kopi, bensin, atau pemasukan masuk siang ini? Catat dulu selagi masih ingat nominalnya!" },
        { "Pengingat Siang DuitKu", "Jangan biarkan pengeluaran kecil lewat tanpa jejak. Luangkan 10 detik untuk update buku kasmu." },
        { "Halo! Ada Mutasi Baru?", "Setengah hari sudah berjalan—yuk catat pemasukan atau pengeluaranmu supaya kuota anggaran tetap aman." }
    };

    private static final String[][] EVENING_POOL = new String[][] {
        { "Saatnya Rekap Malam!", "Sebelum istirahat, yuk cek sebentar: ada pengeluaran atau pemasukan hari ini yang belum masuk ke DuitKu?" },
        { "Evaluasi Singkat Malam Ini", "Hari hampir selesai—pastikan semua mutasi hari ini sudah tercatat rapi agar grafik bulananmu akurat." },
        { "Tutup Hari dengan Keuangan Rapi", "Ada belanja sore, makan malam, atau transfer masuk hari ini? Yuk lengkapi catatan kasmu sebelum tidur." },
        { "Catatan Harian DuitKu", "Kebiasaan kecil mencatat setiap malam bikin anggaran bulanan jauh lebih terkendali. Yuk cek kas hari ini!" }
    };

    private DuitKuNotifyHelper() {}

    public static boolean hasNotificationPermission(Context context) {
        if (Build.VERSION.SDK_INT >= 33) {
            return context.checkSelfPermission("android.permission.POST_NOTIFICATIONS") == PackageManager.PERMISSION_GRANTED;
        }
        return true;
    }

    public static void ensureHighPriorityChannel(Context context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return;
        }
        NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;

        NotificationChannel existing = nm.getNotificationChannel(CHANNEL_ID);
        if (existing != null) return;

        NotificationChannel channel = new NotificationChannel(
            CHANNEL_ID,
            "Notifikasi Utama & Pengingat DuitKu",
            NotificationManager.IMPORTANCE_HIGH
        );
        channel.setDescription("Menampilkan pop-up notifikasi penting dan pengingat kas harian di bagian atas layar dengan suara.");

        Uri soundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION);
        if (soundUri == null) {
            soundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE);
        }
        AudioAttributes audioAttrs = new AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build();
        channel.setSound(soundUri, audioAttrs);
        channel.enableVibration(true);
        channel.setVibrationPattern(new long[] { 0L, 260L, 120L, 260L });
        channel.enableLights(true);
        channel.setLightColor(0xFF10B981);
        channel.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        channel.setShowBadge(true);

        nm.createNotificationChannel(channel);
    }

    @SuppressWarnings("deprecation")
    public static boolean showHeadsUpNotification(Context context, int notifId, String title, String message) {
        if (!hasNotificationPermission(context)) {
            return false;
        }
        ensureHighPriorityChannel(context);

        NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return false;

        int smallIcon = context.getResources().getIdentifier("ic_stat_duitku", "drawable", context.getPackageName());
        if (smallIcon == 0) {
            smallIcon = context.getApplicationInfo().icon;
        }

        Intent launchIntent = context.getPackageManager().getLaunchIntentForPackage(context.getPackageName());
        PendingIntent contentIntent = null;
        if (launchIntent != null) {
            launchIntent.addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK);
            int piFlags = PendingIntent.FLAG_UPDATE_CURRENT;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                piFlags |= PendingIntent.FLAG_IMMUTABLE;
            }
            contentIntent = PendingIntent.getActivity(context, notifId, launchIntent, piFlags);
        }

        String safeTitle = (title == null || title.trim().isEmpty()) ? "DuitKu" : title.trim();
        String safeBody = (message == null) ? "" : message.trim();

        Notification.Builder builder;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            builder = new Notification.Builder(context, CHANNEL_ID);
        } else {
            builder = new Notification.Builder(context)
                .setPriority(Notification.PRIORITY_MAX)
                .setDefaults(Notification.DEFAULT_ALL);
        }

        builder.setSmallIcon(smallIcon)
            .setColor(0xFF163D32)
            .setContentTitle(safeTitle)
            .setContentText(safeBody)
            .setStyle(new Notification.BigTextStyle().bigText(safeBody).setBigContentTitle(safeTitle))
            .setCategory(Notification.CATEGORY_MESSAGE)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .setWhen(System.currentTimeMillis())
            .setShowWhen(true);

        if (contentIntent != null) {
            builder.setContentIntent(contentIntent);
        }

        nm.notify(notifId, builder.build());
        return true;
    }

    public static boolean markSeenIfNew(Context context, String rawId) {
        if (rawId == null || rawId.trim().isEmpty()) return false;
        String key = rawId.trim();
        synchronized (SEEN_LOCK) {
            SharedPreferences prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
            String rawJson = prefs.getString("seen_ids_json", "[]");
            try {
                JSONArray arr = new JSONArray(rawJson);
                for (int i = 0; i < arr.length(); i++) {
                    if (key.equals(arr.optString(i))) {
                        return false;
                    }
                }
                JSONArray nextArr = new JSONArray();
                int start = Math.max(0, arr.length() - 119);
                for (int i = start; i < arr.length(); i++) {
                    nextArr.put(arr.optString(i));
                }
                nextArr.put(key);
                prefs.edit().putString("seen_ids_json", nextArr.toString()).apply();
                return true;
            } catch (Exception ignored) {
                JSONArray fallback = new JSONArray();
                fallback.put(key);
                prefs.edit().putString("seen_ids_json", fallback.toString()).apply();
                return true;
            }
        }
    }

    public static void seedSeenIds(Context context, JSONArray ids) {
        if (ids == null || ids.length() == 0) return;
        synchronized (SEEN_LOCK) {
            SharedPreferences prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
            String rawJson = prefs.getString("seen_ids_json", "[]");
            try {
                JSONArray cur = new JSONArray(rawJson);
                for (int i = 0; i < ids.length(); i++) {
                    String candidate = String.valueOf(ids.opt(i)).trim();
                    if (candidate.isEmpty()) continue;
                    boolean exists = false;
                    for (int j = 0; j < cur.length(); j++) {
                        if (candidate.equals(cur.optString(j))) {
                            exists = true;
                            break;
                        }
                    }
                    if (!exists) cur.put(candidate);
                }
                JSONArray trimmed = new JSONArray();
                int start = Math.max(0, cur.length() - 120);
                for (int i = start; i < cur.length(); i++) {
                    trimmed.put(cur.optString(i));
                }
                prefs.edit().putString("seen_ids_json", trimmed.toString()).apply();
            } catch (Exception ignored) {}
        }
    }

    public static int pollServerNotificationsOnce(Context context) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        String apiBase = prefs.getString("api_base", "").trim();
        String token = prefs.getString("auth_token", "").trim();
        if (apiBase.isEmpty() || token.isEmpty()) {
            return 0;
        }

        HttpURLConnection conn = null;
        try {
            URL url = new URL(apiBase.replaceAll("/+$", "") + "/api/state/notifications/poll");
            conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("GET");
            conn.setConnectTimeout(6000);
            conn.setReadTimeout(6000);
            conn.setRequestProperty("Accept", "application/json");
            conn.setRequestProperty("Authorization", "Bearer " + token);

            int status = conn.getResponseCode();
            if (status != 200) {
                return 0;
            }

            InputStream is = conn.getInputStream();
            BufferedReader reader = new BufferedReader(new InputStreamReader(is, "UTF-8"));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                sb.append(line);
            }
            reader.close();

            JSONObject json = new JSONObject(sb.toString());
            JSONArray list = json.optJSONArray("notifications");
            if (list == null || list.length() == 0) {
                return 0;
            }

            int shownCount = 0;
            int limit = Math.min(3, list.length());
            for (int i = 0; i < limit; i++) {
                JSONObject item = list.optJSONObject(i);
                if (item == null) continue;
                long rawId = item.optLong("id", 0L);
                if (rawId <= 0L) continue;
                if (markSeenIfNew(context, String.valueOf(rawId))) {
                    String title = item.optString("title", "DuitKu");
                    String msg = item.optString("message", "");
                    int notifId = 20000 + (int) (Math.abs(rawId) % 10000L);
                    if (showHeadsUpNotification(context, notifId, title, msg)) {
                        shownCount++;
                    }
                }
            }
            return shownCount;
        } catch (Exception ignored) {
            return 0;
        } finally {
            if (conn != null) {
                conn.disconnect();
            }
        }
    }

    public static void scheduleBackgroundPollAlarm(Context context) {
        AlarmManager am = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;

        SharedPreferences prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        String token = prefs.getString("auth_token", "").trim();

        Intent intent = new Intent(context, DuitKuNotifyReceiver.class);
        intent.setAction(ACTION_BG_POLL);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            flags |= PendingIntent.FLAG_IMMUTABLE;
        }
        PendingIntent pi = PendingIntent.getBroadcast(context, REQ_BG_POLL, intent, flags);

        if (token.isEmpty()) {
            am.cancel(pi);
            return;
        }

        am.setInexactRepeating(
            AlarmManager.ELAPSED_REALTIME_WAKEUP,
            SystemClock.elapsedRealtime() + 10 * 60 * 1000L,
            AlarmManager.INTERVAL_FIFTEEN_MINUTES,
            pi
        );
    }

    public static void scheduleDailyReminders(Context context) {
        AlarmManager am = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;

        SharedPreferences prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        boolean enabled = prefs.getBoolean("reminder_enabled", true);
        int middayH = prefs.getInt("midday_hour", 12);
        int middayM = prefs.getInt("midday_minute", 0);
        int eveningH = prefs.getInt("evening_hour", 21);
        int eveningM = prefs.getInt("evening_minute", 0);

        scheduleSingleSlot(context, am, enabled, "midday", REQ_MIDDAY, middayH, middayM);
        scheduleSingleSlot(context, am, enabled, "evening", REQ_EVENING, eveningH, eveningM);
    }

    private static void scheduleSingleSlot(
        Context context,
        AlarmManager am,
        boolean enabled,
        String slot,
        int reqCode,
        int hour,
        int minute
    ) {
        Intent intent = new Intent(context, DuitKuNotifyReceiver.class);
        intent.setAction(ACTION_DAILY_REMINDER);
        intent.putExtra("slot", slot);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            flags |= PendingIntent.FLAG_IMMUTABLE;
        }
        PendingIntent pi = PendingIntent.getBroadcast(context, reqCode, intent, flags);

        am.cancel(pi);
        if (!enabled) return;

        Calendar cal = Calendar.getInstance();
        cal.set(Calendar.HOUR_OF_DAY, hour);
        cal.set(Calendar.MINUTE, minute);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        if (cal.getTimeInMillis() <= System.currentTimeMillis() + 5000L) {
            cal.add(Calendar.DAY_OF_YEAR, 1);
        }

        // setWindow works reliably across Android 7 - 15 without requiring restricted SCHEDULE_EXACT_ALARM
        am.setWindow(AlarmManager.RTC_WAKEUP, cal.getTimeInMillis(), 4 * 60 * 1000L, pi);
    }

    public static void fireRandomReminderForSlot(Context context, String slot) {
        String[][] pool = "evening".equalsIgnoreCase(slot) ? EVENING_POOL : MIDDAY_POOL;
        int idx = new Random().nextInt(pool.length);
        int notifId = "evening".equalsIgnoreCase(slot) ? 1021 : 1012;
        showHeadsUpNotification(context, notifId, pool[idx][0], pool[idx][1]);
    }
}

package id.mukutist.duitku.notify;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;

import org.apache.cordova.CallbackContext;
import org.apache.cordova.CordovaPlugin;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public class DuitKuNotifyPlugin extends CordovaPlugin {
    private static final int REQ_POST_NOTIF = 9205;
    private static ScheduledExecutorService bgPoller;
    private CallbackContext pendingPermCallback;

    @Override
    protected void pluginInitialize() {
        Context appCtx = cordova.getActivity().getApplicationContext();
        DuitKuNotifyHelper.ensureHighPriorityChannel(appCtx);
        startInProcessBackgroundPoller(appCtx);
    }

    private synchronized void startInProcessBackgroundPoller(final Context appCtx) {
        if (bgPoller != null && !bgPoller.isShutdown()) {
            return;
        }
        bgPoller = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "DuitKuNativeBgPoll");
            t.setDaemon(true);
            return t;
        });
        // Runs even when WebView JS timers are paused while user is playing games / switching apps
        bgPoller.scheduleWithFixedDelay(() -> {
            try {
                int count = DuitKuNotifyHelper.pollServerNotificationsOnce(appCtx);
                if (count > 0 && cordova != null && cordova.getActivity() != null) {
                    cordova.getActivity().runOnUiThread(() -> {
                        if (webView != null) {
                            webView.loadUrl("javascript:window.dispatchEvent(new CustomEvent('duitku:native-notif-arrived'));");
                        }
                    });
                }
            } catch (Exception ignored) {}
        }, 10L, 18L, TimeUnit.SECONDS);
    }

    @Override
    public boolean execute(String action, JSONArray args, CallbackContext callbackContext) throws JSONException {
        final Activity activity = cordova.getActivity();
        final Context appCtx = activity.getApplicationContext();

        if ("requestPermission".equals(action)) {
            DuitKuNotifyHelper.ensureHighPriorityChannel(appCtx);
            if (Build.VERSION.SDK_INT >= 33) {
                final String perm = "android.permission.POST_NOTIFICATIONS";
                if (!cordova.hasPermission(perm)) {
                    this.pendingPermCallback = callbackContext;
                    cordova.requestPermission(this, REQ_POST_NOTIF, perm);
                    return true;
                }
            }
            JSONObject res = new JSONObject();
            res.put("granted", true);
            callbackContext.success(res);
            return true;
        }

        if ("configureAuth".equals(action)) {
            final JSONObject cfg = args.optJSONObject(0);
            cordova.getThreadPool().execute(() -> {
                if (cfg != null) {
                    String apiBase = cfg.optString("apiBaseUrl", "").trim();
                    String token = cfg.optString("token", "").trim();
                    JSONArray seenIds = cfg.optJSONArray("seenIds");

                    SharedPreferences prefs = appCtx.getSharedPreferences(DuitKuNotifyHelper.PREFS_NAME, Context.MODE_PRIVATE);
                    prefs.edit()
                        .putString("api_base", apiBase)
                        .putString("auth_token", token)
                        .apply();

                    if (seenIds != null) {
                        DuitKuNotifyHelper.seedSeenIds(appCtx, seenIds);
                    }
                    DuitKuNotifyHelper.scheduleBackgroundPollAlarm(appCtx);
                    startInProcessBackgroundPoller(appCtx);
                }
                callbackContext.success();
            });
            return true;
        }

        if ("clearAuth".equals(action)) {
            cordova.getThreadPool().execute(() -> {
                SharedPreferences prefs = appCtx.getSharedPreferences(DuitKuNotifyHelper.PREFS_NAME, Context.MODE_PRIVATE);
                prefs.edit().remove("auth_token").apply();
                DuitKuNotifyHelper.scheduleBackgroundPollAlarm(appCtx);
                callbackContext.success();
            });
            return true;
        }

        if ("show".equals(action)) {
            final JSONObject opts = args.optJSONObject(0);
            cordova.getThreadPool().execute(() -> {
                try {
                    if (opts == null) {
                        callbackContext.error("Missing notification options");
                        return;
                    }
                    String rawId = String.valueOf(opts.opt("id") != null ? opts.opt("id") : System.currentTimeMillis());
                    String title = opts.optString("title", "DuitKu");
                    String text = opts.optString("text", opts.optString("message", ""));
                    boolean force = opts.optBoolean("force", false);

                    boolean shouldShow = force || DuitKuNotifyHelper.markSeenIfNew(appCtx, rawId);
                    boolean shown = false;
                    if (shouldShow) {
                        int numericId;
                        try {
                            long parsed = Long.parseLong(rawId.replaceAll("[^0-9]", ""));
                            numericId = 20000 + (int) (Math.abs(parsed) % 10000L);
                        } catch (Exception e) {
                            numericId = 20999;
                        }
                        if (force) {
                            numericId = opts.optInt("numericId", 1099);
                        }
                        shown = DuitKuNotifyHelper.showHeadsUpNotification(appCtx, numericId, title, text);
                    }
                    JSONObject res = new JSONObject();
                    res.put("shown", shown);
                    callbackContext.success(res);
                } catch (Exception e) {
                    callbackContext.error(e.getMessage());
                }
            });
            return true;
        }

        if ("configureReminders".equals(action)) {
            final JSONObject prefsObj = args.optJSONObject(0);
            cordova.getThreadPool().execute(() -> {
                if (prefsObj != null) {
                    boolean enabled = prefsObj.optBoolean("enabled", true);
                    int middayH = prefsObj.optInt("middayHour", 12);
                    int middayM = prefsObj.optInt("middayMinute", 0);
                    int eveningH = prefsObj.optInt("eveningHour", 21);
                    int eveningM = prefsObj.optInt("eveningMinute", 0);

                    SharedPreferences prefs = appCtx.getSharedPreferences(DuitKuNotifyHelper.PREFS_NAME, Context.MODE_PRIVATE);
                    prefs.edit()
                        .putBoolean("reminder_enabled", enabled)
                        .putInt("midday_hour", middayH)
                        .putInt("midday_minute", middayM)
                        .putInt("evening_hour", eveningH)
                        .putInt("evening_minute", eveningM)
                        .apply();

                    DuitKuNotifyHelper.scheduleDailyReminders(appCtx);
                }
                callbackContext.success();
            });
            return true;
        }

        return false;
    }

    @Override
    public void onRequestPermissionResult(int requestCode, String[] permissions, int[] grantResults) throws JSONException {
        if (requestCode == REQ_POST_NOTIF && pendingPermCallback != null) {
            CallbackContext cb = pendingPermCallback;
            pendingPermCallback = null;
            boolean granted = grantResults != null && grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED;
            if (granted) {
                Context appCtx = cordova.getActivity().getApplicationContext();
                DuitKuNotifyHelper.ensureHighPriorityChannel(appCtx);
                DuitKuNotifyHelper.scheduleDailyReminders(appCtx);
            }
            JSONObject res = new JSONObject();
            res.put("granted", granted);
            cb.success(res);
        }
    }
}

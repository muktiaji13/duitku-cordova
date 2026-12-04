package id.mukutist.duitku.notify;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class DuitKuNotifyReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(final Context context, final Intent intent) {
        if (intent == null || context == null) return;
        final String action = intent.getAction();
        final Context appCtx = context.getApplicationContext();

        if (DuitKuNotifyHelper.ACTION_DAILY_REMINDER.equals(action)) {
            String slot = intent.getStringExtra("slot");
            DuitKuNotifyHelper.fireRandomReminderForSlot(appCtx, slot != null ? slot : "midday");
            DuitKuNotifyHelper.scheduleDailyReminders(appCtx);
            return;
        }

        if (DuitKuNotifyHelper.ACTION_BG_POLL.equals(action)) {
            final PendingResult pending = goAsync();
            new Thread(() -> {
                try {
                    DuitKuNotifyHelper.pollServerNotificationsOnce(appCtx);
                } finally {
                    pending.finish();
                }
            }).start();
        }
    }
}

package id.mukutist.duitku.notify;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class DuitKuBootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        if (context == null || intent == null) return;
        String action = intent.getAction();
        if (Intent.ACTION_BOOT_COMPLETED.equals(action) || Intent.ACTION_MY_PACKAGE_REPLACED.equals(action)) {
            Context appCtx = context.getApplicationContext();
            DuitKuNotifyHelper.ensureHighPriorityChannel(appCtx);
            DuitKuNotifyHelper.scheduleDailyReminders(appCtx);
            DuitKuNotifyHelper.scheduleBackgroundPollAlarm(appCtx);
        }
    }
}

package com.jaroen.batteryicon;

import android.content.*;
import android.provider.Settings;
import android.service.notification.*;

public class Notice extends NotificationListenerService {
  public void onNotificationPosted(StatusBarNotification n) {
    String p = n.getPackageName();
    if (!BatteryService.running || !Settings.canDrawOverlays(this) || n.isOngoing()) return;
    android.content.SharedPreferences s = getSharedPreferences("lantern", 0);
    boolean ok =
        (p.equals("jp.naver.line.android") && s.getBoolean("line", true))
            || (p.equals("com.facebook.orca") && s.getBoolean("messenger", false))
            || ((p.equals("com.google.android.apps.messaging") || p.equals("com.android.mms"))
                && s.getBoolean("sms", true));
    if (ok) startForegroundService(new Intent(this, BatteryService.class).setAction("notice"));
  }
}

package com.jaroen.batteryicon;

import android.app.*;
import android.content.*;
import android.os.*;

public class Reminder extends BroadcastReceiver {
  static void clearPending(Context c) {
    for (String k : c.getSharedPreferences("tools", 0).getAll().keySet())
      if (k.startsWith("alarm_")) cancel(c, Integer.parseInt(k.substring(6)));
  }

  static void record(Context c, String msg, String status) {
    SharedPreferences st = c.getSharedPreferences("tools", 0);
    try {
      org.json.JSONArray a = new org.json.JSONArray(st.getString("history", "[]"));
      a.put(
          new org.json.JSONObject()
              .put("time", System.currentTimeMillis())
              .put("status", status)
              .put("msg", msg));
      while (a.length() > 200) a.remove(0);
      st.edit().putString("history", a.toString()).apply();
    } catch (Exception ex) {
      android.util.Log.w("Reminder", "History unavailable", ex);
    }
  }

  static void schedule(Context c, long when, String msg) {
    save(c, (int) (System.nanoTime() & 0x7fffffff), when, msg);
  }

  static void save(Context c, int id, long when, String msg) {
    try {
      org.json.JSONObject j = new org.json.JSONObject();
      j.put("when", when);
      j.put("msg", msg);
      c.getSharedPreferences("tools", 0).edit().putString("alarm_" + id, j.toString()).apply();
    } catch (Exception e) {
    }
    arm(c, id, when, msg);
  }

  static void cancel(Context c, int id) {
    PendingIntent p =
        PendingIntent.getBroadcast(
            c,
            id,
            new Intent(c, Reminder.class),
            PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_NO_CREATE);
    if (p != null) {
      c.getSystemService(AlarmManager.class).cancel(p);
      p.cancel();
    }
    c.getSharedPreferences("tools", 0).edit().remove("alarm_" + id).apply();
  }

  static void restore(Context c) {
    for (java.util.Map.Entry<String, ?> e : c.getSharedPreferences("tools", 0).getAll().entrySet())
      if (e.getKey().startsWith("alarm_"))
        try {
          org.json.JSONObject j = new org.json.JSONObject((String) e.getValue());
          arm(
              c,
              Integer.parseInt(e.getKey().substring(6)),
              Math.max(System.currentTimeMillis() + 1000, j.getLong("when")),
              j.getString("msg"));
        } catch (Exception ex) {
        }
  }

  static void arm(Context c, int id, long when, String msg) {
    Intent i = new Intent(c, Reminder.class).putExtra("msg", msg).putExtra("id", id);
    PendingIntent p =
        PendingIntent.getBroadcast(
            c, id, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    AlarmManager a = c.getSystemService(AlarmManager.class);
    if (Build.VERSION.SDK_INT < 31 || a.canScheduleExactAlarms())
      a.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, when, p);
    else a.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, when, p);
  }

  public void onReceive(Context c, Intent i) {
    if (Intent.ACTION_BOOT_COMPLETED.equals(i.getAction())) {
      restore(c);
      return;
    }
    String key = "alarm_" + i.getIntExtra("id", -1);
    SharedPreferences st = c.getSharedPreferences("tools", 0);
    if (!st.contains(key)) return;
    st.edit().remove(key).apply();
    String msg = i.getStringExtra("msg");
    if (msg == null) return;
    record(c, msg, "due");
    NotificationManager n = c.getSystemService(NotificationManager.class);
    n.createNotificationChannel(
        new NotificationChannel(
            "reminders",
            Ui.t(c, "โคมจิ๋วเตือน", "Reminders"),
            NotificationManager.IMPORTANCE_HIGH));
    PendingIntent p =
        PendingIntent.getActivity(
            c, 0, new Intent(c, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
    try {
      n.notify(
          (int) System.currentTimeMillis(),
          new Notification.Builder(c, "reminders")
              .setSmallIcon(android.R.drawable.ic_dialog_info)
              .setContentTitle(Ui.t(c, "โคมจิ๋วมาเตือนแล้ว", "KomJiw reminder"))
              .setContentText(msg)
              .setStyle(new Notification.BigTextStyle().bigText(msg))
              .setContentIntent(p)
              .setAutoCancel(true)
              .build());
    } catch (Exception e) {
    }
    if (BatteryService.running
        && BatteryService.tools != null
        && BatteryService.tools.panel == null
        && BatteryService.tools.wheel == null
        && !c.getSharedPreferences("lantern", 0).getBoolean("focus", false))
      try {
        BatteryService.tools.alert(msg);
      } catch (Exception e) {
      }
  }
}

package com.jaroen.batteryicon;

import android.content.ActivityNotFoundException;
import android.content.ContentUris;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.provider.CalendarContract;
import android.view.ContextThemeWrapper;
import android.widget.CalendarView;
import android.widget.LinearLayout;
import android.widget.Toast;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

final class CalendarShortcut {
  private CalendarShortcut() {}

  static Intent atTime(long millis) {
    Uri time = CalendarContract.CONTENT_URI.buildUpon().appendPath("time").build();
    return new Intent(Intent.ACTION_VIEW, ContentUris.withAppendedId(time, millis))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
  }

  private static boolean start(Context context, Intent intent) {
    try {
      // Launch directly. Package visibility can hide installed handlers from resolveActivity.
      context.startActivity(intent);
      return true;
    } catch (ActivityNotFoundException | SecurityException unavailable) {
      return false;
    }
  }

  static boolean launch(Context context, long millis) {
    return start(context, atTime(millis))
        || start(
            context,
            Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CALENDAR)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
  }

  // The alarm editor accepts minutes. Never roll the user's selected date into tomorrow.
  static long suggestedTime(LocalDate date, Instant now, ZoneId zone) {
    LocalDate today = now.atZone(zone).toLocalDate();
    if (date.isBefore(today)) return -1;
    if (date.isAfter(today)) return date.atTime(9, 0).atZone(zone).toInstant().toEpochMilli();
    long lastMinute = today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() - 60000L;
    return lastMinute > now.toEpochMilli()
        ? Math.min(lastMinute, now.toEpochMilli() + 600000L)
        : -1;
  }

  static void open(QuickTools tools) {
    boolean local = tools.settings().getBoolean("localCalendar", false);
    Context c = tools.c;
    if (!local && launch(c, System.currentTimeMillis())) {
      tools.close();
      return;
    }

    tools.frame(Ui.t(c, "ปฏิทินโคมจิ๋ว", "KomJiw calendar"), false);
    if (!local) {
      Toast.makeText(
              c,
              Ui.t(
                  c,
                  "เปิดปฏิทินของเครื่องไม่ได้ จึงใช้ปฏิทินโคมจิ๋ว",
                  "Device calendar unavailable. Showing KomJiw calendar."),
              Toast.LENGTH_LONG)
          .show();
    }
    Context themed =
        new ContextThemeWrapper(
            c, Ui.dark(c) ? android.R.style.Theme_Material : android.R.style.Theme_Material_Light);
    CalendarView calendar = new CalendarView(themed);
    tools.panel.addView(calendar, new LinearLayout.LayoutParams(-1, -2));
    if (tools.settings().getBoolean("menuReminder", true)) {
      tools.button(
          Ui.t(c, "ตั้งเตือนวันที่เลือก", "Remind me on this date"),
          () -> {
            ZoneId zone = ZoneId.systemDefault();
            LocalDate date = Instant.ofEpochMilli(calendar.getDate()).atZone(zone).toLocalDate();
            long when = suggestedTime(date, Instant.now(), zone);
            if (when < 0) {
              Toast.makeText(
                      c,
                      Ui.t(
                          c,
                          "โปรดเลือกวันที่ยังตั้งเตือนล่วงหน้าได้",
                          "Choose a date with time remaining"),
                      Toast.LENGTH_SHORT)
                  .show();
              return;
            }
            tools.editAlarm(-1, "", when);
          });
    }
    tools.button(
        Ui.t(c, "เปิดแอปปฏิทินของเครื่อง", "Open device calendar"),
        () -> {
          if (launch(c, calendar.getDate())) tools.close();
          else
            Toast.makeText(
                    c,
                    Ui.t(c, "ไม่พบแอปปฏิทินที่เปิดได้", "No available calendar app"),
                    Toast.LENGTH_LONG)
                .show();
        });
  }
}

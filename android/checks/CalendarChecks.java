package com.jaroen.batteryicon;

import android.content.*;
import java.time.*;
import java.util.ArrayList;

public class CalendarChecks {
  static final long TODAY = 1788751200000L;

  static class Device extends ContextWrapper {
    final int failures;
    final ArrayList<Intent> calls = new ArrayList<>();

    Device(int failures) {
      super(null);
      this.failures = failures;
    }

    @Override
    public void startActivity(Intent intent) {
      calls.add(intent);
      assert (intent.getFlags() & Intent.FLAG_ACTIVITY_NEW_TASK) != 0;
      if (calls.size() <= failures) {
        if (calls.size() == 1) throw new ActivityNotFoundException();
        throw new SecurityException();
      }
    }
  }

  public static void main(String[] args) {
    for (int failures = 0; failures <= 2; failures++) {
      Device device = new Device(failures);
      boolean launched = CalendarShortcut.launch(device, TODAY);
      assert launched == (failures < 2);
      assert device.calls.size() == Math.min(failures + 1, 2);
      Intent first = device.calls.get(0);
      assert Intent.ACTION_VIEW.equals(first.getAction());
      assert ("content://com.android.calendar/time/" + TODAY).equals(first.getDataString());
      if (failures > 0) {
        Intent selector = device.calls.get(1).getSelector();
        assert Intent.ACTION_MAIN.equals(selector.getAction());
        assert selector.hasCategory(Intent.CATEGORY_APP_CALENDAR);
      }
    }
    ZoneId zone = ZoneId.of("Asia/Bangkok");
    LocalDate today = LocalDate.of(2026, 12, 22);
    Instant now = today.atTime(23, 55).atZone(zone).toInstant();
    assert CalendarShortcut.suggestedTime(today, now, zone)
        == today.atTime(23, 59).atZone(zone).toInstant().toEpochMilli();
    assert CalendarShortcut.suggestedTime(today, now.plusSeconds(245), zone) == -1;
    assert CalendarShortcut.suggestedTime(today.minusDays(1), now, zone) == -1;
    assert CalendarShortcut.suggestedTime(today.plusDays(1), now, zone)
        == today.plusDays(1).atTime(9, 0).atZone(zone).toInstant().toEpochMilli();
    System.out.println("Calendar date, application selector and unavailable-app routes passed.");
  }
}

package com.jaroen.batteryicon;

import android.app.*;
import android.content.*;
import android.graphics.PixelFormat;
import android.os.*;
import android.view.*;
import android.widget.*;

public class QuickTools {
  final Context c;
  final WindowManager wm;
  ScrollView outer;
  LinearLayout panel;
  WindowManager.LayoutParams p;

  QuickTools(Context c) {
    this.c = c;
    wm = c.getSystemService(WindowManager.class);
  }

  void close() {
    if (panel != null) {
      wm.removeView(outer);
      panel = null;
    }
  }

  void frame(String title, boolean bottom) {
    close();
    panel = new LinearLayout(c);
    panel.setOrientation(1);
    panel.setPadding(12, 12, 12, 12);
    panel.setBackgroundColor(Ui.dark(c) ? 0xff301e24 : 0xfffdf3df);
    TextView t = new TextView(c);
    t.setText(title);
    t.setTextSize(20);
    t.setTextColor(0xff801e2e);
    panel.addView(t);
    p =
        new WindowManager.LayoutParams(
            Math.min(
                c.getResources().getDisplayMetrics().widthPixels - 24,
                (int) (320 * c.getResources().getDisplayMetrics().density)),
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            0,
            PixelFormat.TRANSLUCENT);
    p.gravity = bottom ? Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL : Gravity.CENTER;
    p.softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE;
    outer = new ScrollView(c);
    outer.addView(panel);
    wm.addView(outer, p);
    outer.post(
        () -> {
          if (panel != null) Ui.style(panel);
        });
    button(Ui.t(c, "ปิด", "Close"), () -> close());
  }

  void button(String t, Runnable r) {
    Button b = new Button(c);
    b.setText(t);
    panel.addView(b);
    b.setOnClickListener(v -> r.run());
  }

  void care(String msg) {
    Toast.makeText(c, msg, Toast.LENGTH_LONG).show();
  }

  void opacity() {
    frame(Ui.t(c, "ความโปร่งใส", "Opacity"), false);
    android.content.SharedPreferences pref = c.getSharedPreferences("lantern", 0);
    SeekBar b = new SeekBar(c);
    b.setMax(90);
    b.setProgress(pref.getInt("opacity", 100) - 10);
    panel.addView(b);
    b.setOnSeekBarChangeListener(
        new SeekBar.OnSeekBarChangeListener() {
          public void onProgressChanged(SeekBar s, int p, boolean u) {
            pref.edit().putInt("opacity", p + 10).apply();
          }

          public void onStartTrackingTouch(SeekBar s) {}

          public void onStopTrackingTouch(SeekBar s) {}
        });
  }

  void countdown() {
    frame(Ui.t(c, "นับถอยหลัง", "Countdown"), false);
    for (int m : new int[] {1, 5, 10, 15, 30, 60})
      button(
          m + Ui.t(c, " นาที", " min"),
          () -> {
            Reminder.schedule(
                c,
                System.currentTimeMillis() + m * 60000L,
                Ui.t(c, "ครบเวลา ", "Timer • ") + m + Ui.t(c, " นาทีแล้ว", " min elapsed"));
            close();
          });
  }

  void todo() {
    frame(Ui.t(c, "สิ่งที่ต้องทำ", "Tasks"), false);
    android.content.SharedPreferences st = c.getSharedPreferences("tools", 0);
    org.json.JSONArray arr;
    try {
      arr = new org.json.JSONArray(st.getString("todo", "[]"));
    } catch (Exception e) {
      arr = new org.json.JSONArray();
    }
    final org.json.JSONArray items = arr;
    EditText input = new EditText(c);
    input.setHint(Ui.t(c, "เพิ่มรายการ", "New task"));
    panel.addView(input);
    button(
        Ui.t(c, "เพิ่ม", "Add"),
        () -> {
          if (input.length() > 0) {
            items.put(input.getText().toString());
            st.edit().putString("todo", items.toString()).apply();
            todo();
          }
        });
    ScrollView sc = new ScrollView(c);
    LinearLayout list = new LinearLayout(c);
    list.setOrientation(1);
    sc.addView(list);
    panel.addView(sc, new LinearLayout.LayoutParams(-1, 300));
    for (int i = 0; i < items.length(); i++) {
      final int idx = i;
      Button b = new Button(c);
      b.setText("✓ " + items.optString(i));
      list.addView(b);
      b.setOnClickListener(
          v -> {
            items.remove(idx);
            st.edit().putString("todo", items.toString()).apply();
            todo();
          });
    }
  }

  static final String[] ids = {
    "Notes",
    "Calc",
    "Reminder",
    "Timer",
    "Opacity",
    "Todo",
    "Hide",
    "Watch",
    "Calendar",
    "Brightness",
    "Favorite",
    "Torch",
    "Voice"
  };
  static final String[] names = {
    "โน้ต",
    "เครื่องคิดเลข",
    "เตือน",
    "นับถอยหลัง",
    "ความโปร่งใส",
    "งาน",
    "ซ่อน",
    "จับเวลา",
    "ปฏิทิน",
    "ความสว่าง",
    "แอปโปรด",
    "ไฟฉาย",
    "เสียง"
  };
  static final String defaults = "Notes,Calc,Reminder,Timer,Opacity";

  SharedPreferences settings() {
    return c.getSharedPreferences("lantern", 0);
  }

  void tool(String key) {
    if (!settings().getBoolean("menu" + key, true)) return;
    switch (key) {
      case "Todo":
        button(Ui.t(c, "สิ่งที่ต้องทำ", "Tasks"), () -> todo());
        break;
      case "Hide":
        button(
            Ui.t(c, "ซ่อนชั่วคราว", "Timed hide"),
            () -> {
              frame(Ui.t(c, "ซ่อนชั่วคราว", "Timed hide"), false);
              for (int m : new int[] {15, 30, 60})
                button(
                    m + Ui.t(c, " นาที", " min"),
                    () -> {
                      close();
                      c.startForegroundService(
                          new Intent(c, BatteryService.class)
                              .setAction("hideTimed")
                              .putExtra("minutes", m));
                    });
            });
        break;
      case "Watch":
        button(
            Ui.t(c, "นาฬิกาจับเวลา", "Stopwatch"),
            () -> {
              frame(Ui.t(c, "นาฬิกาจับเวลา", "Stopwatch"), false);
              Chronometer ch = new Chronometer(c);
              ch.setTextSize(32);
              panel.addView(ch);
              button(
                  Ui.t(c, "เริ่ม", "Start"),
                  () -> {
                    ch.setBase(SystemClock.elapsedRealtime());
                    ch.start();
                  });
              button(Ui.t(c, "หยุด", "Stop"), () -> ch.stop());
              button(
                  Ui.t(c, "รีเซ็ต", "Reset"),
                  () -> {
                    ch.stop();
                    ch.setBase(SystemClock.elapsedRealtime());
                  });
            });
        break;
      case "Calendar":
        button(
            Ui.t(c, "ปฏิทิน", "Calendar"),
            () ->
                launch(
                    new Intent(Intent.ACTION_VIEW, android.provider.CalendarContract.CONTENT_URI)));
        break;
      case "Brightness":
        button(
            Ui.t(c, "ปรับความสว่าง", "Brightness"),
            () -> launch(new Intent(android.provider.Settings.ACTION_DISPLAY_SETTINGS)));
        break;
      case "Notes":
        button(Ui.t(c, "จดโน้ต", "Notes"), () -> note());
        break;
      case "Calc":
        button(Ui.t(c, "เครื่องคิดเลข", "Calculator"), () -> calc());
        break;
      case "Reminder":
        button(Ui.t(c, "ตั้งเตือน", "Reminders"), () -> reminderList());
        break;
      case "Timer":
        button(Ui.t(c, "นับถอยหลัง", "Countdown"), () -> countdown());
        break;
      case "Opacity":
        button(Ui.t(c, "ความโปร่งใส", "Opacity"), () -> opacity());
        break;

      case "Voice":
        button(
            Ui.t(c, "โน้ตเสียง", "Voice note"),
            () -> launch(new Intent(c, MainActivity.class).setAction("voice")));
        break;
      case "Favorite":
        button(
            Ui.t(c, "แอปโปรด", "Favorite"),
            () ->
                launch(
                    c.getPackageManager()
                        .getLaunchIntentForPackage(settings().getString("favorite", ""))));
        break;
      case "Torch":
        button(Ui.t(c, "ไฟฉาย", "Flashlight"), this::torch);
        break;
    }
  }

  String lit;

  void torch() {
    if (c.checkSelfPermission(android.Manifest.permission.CAMERA) != 0) {
      launch(new Intent(c, MainActivity.class).setAction("torchPermission"));
      return;
    }
    try {
      android.hardware.camera2.CameraManager m =
          c.getSystemService(android.hardware.camera2.CameraManager.class);
      if (lit != null) {
        m.setTorchMode(lit, false);
        lit = null;
        return;
      }
      for (String id : m.getCameraIdList())
        if (Boolean.TRUE.equals(
            m.getCameraCharacteristics(id)
                .get(android.hardware.camera2.CameraCharacteristics.FLASH_INFO_AVAILABLE))) {
          m.setTorchMode(id, true);
          lit = id;
          return;
        }
      throw new Exception();
    } catch (Exception ex) {
      Toast.makeText(c, Ui.t(c, "ไฟฉายไม่พร้อม", "Flash unavailable"), 0).show();
    }
  }

  void extras() {
    frame(Ui.t(c, "เครื่องมือทั้งหมด", "All tools"), false);
    for (String key : ids) tool(key);
  }

  void launch(Intent i) {
    try {
      close();
      c.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
    } catch (Exception e) {
      Toast.makeText(c, Ui.t(c, "ไม่พบแอปที่รองรับ", "No compatible app"), 0).show();
    }
  }

  void menu() {
    if (panel != null) {
      close();
      return;
    }
    frame(Ui.t(c, "โคมจิ๋ว • เครื่องมือ", "KomJiw • Tools"), false);
    int count = 0;
    for (String k : settings().getString("order", defaults).split(","))
      if (!k.isEmpty() && count++ < 6) tool(k);
    button(Ui.t(c, "เครื่องมือเพิ่มเติม", "More tools"), () -> extras());
    button(
        Ui.t(c, "ตั้งค่า", "Settings"),
        () -> {
          close();
          c.startActivity(
              new Intent(c, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        });
  }

  org.json.JSONArray notes() {
    try {
      return new org.json.JSONArray(c.getSharedPreferences("tools", 0).getString("notes", "[]"));
    } catch (Exception e) {
      return new org.json.JSONArray();
    }
  }

  void saveNotes(org.json.JSONArray a) {
    c.getSharedPreferences("tools", 0).edit().putString("notes", a.toString()).apply();
  }

  void note() {
    frame(Ui.t(c, "สมุดโน้ตโคมจิ๋ว", "Notebook"), false);
    org.json.JSONArray a = notes();
    button(Ui.t(c, "＋ เพิ่มโน้ต", "＋ New note"), () -> editNote(-1));
    ScrollView sc = new ScrollView(c);
    LinearLayout list = new LinearLayout(c);
    list.setOrientation(1);
    sc.addView(list);
    panel.addView(
        sc,
        new LinearLayout.LayoutParams(
            -1, Math.min(400, c.getResources().getDisplayMetrics().heightPixels / 2)));
    for (int i = a.length() - 1; i >= 0; i--) {
      final int idx = i;
      org.json.JSONObject n = a.optJSONObject(i);
      if (n == null) continue;
      Button b = new Button(c);
      b.setAllCaps(false);
      b.setText(n.optString("title", Ui.t(c, "โน้ต", "Note")));
      list.addView(b);
      b.setOnClickListener(v -> editNote(idx));
    }
  }

  void editNote(int idx) {
    org.json.JSONArray a = notes();
    org.json.JSONObject n = idx < 0 ? new org.json.JSONObject() : a.optJSONObject(idx);
    if (n == null) return;
    frame(Ui.t(c, "แก้ไขโน้ต", "Edit note"), false);
    EditText title = new EditText(c);
    title.setHint(Ui.t(c, "หัวข้อ", "Title"));
    title.setText(n.optString("title"));
    panel.addView(title);
    EditText body = new EditText(c);
    body.setHint(Ui.t(c, "ข้อความ", "Body"));
    body.setMinLines(3);
    body.setText(n.optString("body"));
    panel.addView(body);
    button(
        Ui.t(c, "บันทึก", "Save"),
        () -> {
          try {
            n.put("title", title.getText().toString());
            n.put("body", body.getText().toString());
            if (idx < 0) a.put(n);
            else a.put(idx, n);
            saveNotes(a);
            note();
          } catch (Exception e) {
            Toast.makeText(c, Ui.t(c, "บันทึกไม่สำเร็จ", "Save failed"), 0).show();
          }
        });
    if (settings().getBoolean("menuReminder", true))
      button(
          Ui.t(c, "สร้างการเตือน", "Create reminder"),
          () ->
              editAlarm(
                  -1,
                  title.getText() + " " + body.getText(),
                  System.currentTimeMillis() + 3600000));
    button(
        Ui.t(c, "คัดลอก", "Copy"),
        () ->
            c.getSystemService(android.content.ClipboardManager.class)
                .setPrimaryClip(ClipData.newPlainText("note", body.getText())));
    if (idx >= 0)
      button(
          Ui.t(c, "ลบโน้ต", "Delete note"),
          () -> {
            frame(Ui.t(c, "ยืนยันการลบ", "Confirm deletion"), false);
            button(
                Ui.t(c, "ลบ", "Delete"),
                () -> {
                  a.remove(idx);
                  saveNotes(a);
                  note();
                });
            button(Ui.t(c, "ยกเลิก", "Cancel"), () -> editNote(idx));
          });
  }

  void calc() {
    frame(Ui.t(c, "เครื่องคิดเลข", "Calculator"), false);
    TextView e = new TextView(c);
    e.setTextSize(26);
    e.setText("0");
    panel.addView(e);
    final double[] a = {0};
    final String[] op = {""};
    final boolean[] fresh = {true};
    for (String row : new String[] {"7 8 9 ÷", "4 5 6 ×", "1 2 3 −", "0 . = +", "AC COPY"}) {
      LinearLayout r = new LinearLayout(c);
      panel.addView(r);
      for (String k : row.split(" ")) {
        Button b = new Button(c);
        b.setText(k);
        r.addView(b, new LinearLayout.LayoutParams(0, -2, 1));
        b.setOnClickListener(
            v -> {
              try {
                String t = e.getText().toString();
                if (k.equals("COPY")) {
                  c.getSystemService(android.content.ClipboardManager.class)
                      .setPrimaryClip(ClipData.newPlainText("result", t));
                  return;
                }
                if (k.equals("AC")) {
                  a[0] = 0;
                  op[0] = "";
                  fresh[0] = true;
                  e.setText("0");
                  return;
                }
                if ("÷×−+=".contains(k)) {
                  double n = Double.parseDouble(t);
                  if (!op[0].isEmpty() && !fresh[0]) {
                    switch (op[0]) {
                      case "+":
                        n = a[0] + n;
                        break;
                      case "−":
                        n = a[0] - n;
                        break;
                      case "×":
                        n = a[0] * n;
                        break;
                      case "÷":
                        n = a[0] / n;
                        break;
                    }
                  }
                  a[0] = n;
                  e.setText(Double.toString(n));
                  op[0] = k.equals("=") ? "" : k;
                  fresh[0] = true;
                } else {
                  if (fresh[0]) {
                    t = "";
                    fresh[0] = false;
                  }
                  if (k.equals(".") && t.contains(".")) return;
                  e.setText(t + k);
                }
              } catch (Exception ex) {
                e.setText("0");
                fresh[0] = true;
                op[0] = "";
              }
            });
      }
    }
  }

  void reminderList() {
    frame(Ui.t(c, "รายการแจ้งเตือน", "Reminders"), false);
    button(
        Ui.t(c, "เพิ่มการเตือน", "Add reminder"),
        () -> editAlarm(-1, "", System.currentTimeMillis() + 3600000));
    button(
        Ui.t(c, "ประวัติ", "History"),
        () -> {
          frame(Ui.t(c, "ประวัติ", "History"), false);
          try {
            org.json.JSONArray a =
                new org.json.JSONArray(
                    c.getSharedPreferences("tools", 0).getString("history", "[]"));
            for (int i = a.length() - 1; i >= 0; i--) {
              org.json.JSONObject o = a.getJSONObject(i);
              TextView t = new TextView(c);
              t.setText(
                  new java.text.SimpleDateFormat("dd/MM HH:mm")
                          .format(new java.util.Date(o.getLong("time")))
                      + " • "
                      + ("due".equals(o.optString("status"))
                          ? Ui.t(c, "ถึงเวลา", "Due")
                          : Ui.t(c, "ยกเลิก", "Cancelled"))
                      + "  "
                      + o.optString("msg"));
              panel.addView(t);
            }
          } catch (Exception ignored) {
          }
        });
    for (java.util.Map.Entry<String, ?> e : c.getSharedPreferences("tools", 0).getAll().entrySet())
      if (e.getKey().startsWith("alarm_"))
        try {
          int id = Integer.parseInt(e.getKey().substring(6));
          org.json.JSONObject j = new org.json.JSONObject((String) e.getValue());
          button(
              j.getString("msg")
                  + " • "
                  + new java.text.SimpleDateFormat("dd/MM HH:mm")
                      .format(new java.util.Date(j.getLong("when"))),
              () -> {
                frame(Ui.t(c, "จัดการการเตือน", "Manage reminder"), false);
                button(
                    Ui.t(c, "แก้ไข", "Edit"),
                    () -> editAlarm(id, j.optString("msg"), j.optLong("when")));
                button(
                    Ui.t(c, "ยกเลิกการเตือน", "Cancel reminder"),
                    () -> {
                      Reminder.record(c, j.optString("msg"), "cancel");
                      Reminder.cancel(c, id);
                      reminderList();
                    });
                button(Ui.t(c, "กลับ", "Back"), () -> reminderList());
              });
        } catch (Exception ex) {
        }
  }

  void editAlarm(int id, String text, long time) {
    frame(Ui.t(c, "ตั้งเตือน", "Reminder"), false);
    EditText e = new EditText(c);
    e.setText(text);
    e.setHint(Ui.t(c, "เรื่องที่ต้องทำ", "Message"));
    panel.addView(e);
    EditText d = new EditText(c);
    d.setHint(Ui.t(c, "วันที่ yyyy-MM-dd", "Date yyyy-MM-dd"));
    d.setText(
        new java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)
            .format(new java.util.Date(time)));
    panel.addView(d);
    EditText t = new EditText(c);
    t.setText(
        new java.text.SimpleDateFormat("HH:mm", java.util.Locale.US)
            .format(new java.util.Date(time)));
    t.setHint(Ui.t(c, "เวลา HH:mm", "Time HH:mm"));
    panel.addView(t);
    button(
        Ui.t(c, "บันทึกการเตือน", "Save reminder"),
        () -> {
          try {
            java.text.SimpleDateFormat f =
                new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.US);
            f.setLenient(false);
            long when = f.parse(d.getText() + " " + t.getText()).getTime();
            String msg = e.getText().toString().trim();
            if (when <= System.currentTimeMillis() || msg.isEmpty()) throw new Exception();
            if (id < 0) Reminder.schedule(c, when, msg);
            else Reminder.save(c, id, when, msg);
            Toast.makeText(
                    c,
                    Ui.t(
                        c,
                        "บันทึกแล้ว (เวลาอาจคลาดเคลื่อนตามระบบ)",
                        "Saved (timing depends on Android)"),
                    1)
                .show();
            close();
          } catch (Exception ex) {
            Toast.makeText(
                    c, Ui.t(c, "ตรวจสอบวันที่ เวลา และข้อความ", "Check date, time and message"), 1)
                .show();
          }
        });
  }

  void alert(String msg) {
    frame(Ui.t(c, "โคมจิ๋วมาเตือนแล้ว", "Reminder"), true);
    TextView t = new TextView(c);
    t.setText(msg);
    t.setTextSize(20);
    panel.addView(t);
    button(Ui.t(c, "เสร็จแล้ว", "Done"), () -> close());
    button(
        Ui.t(c, "เลื่อน 10 นาที", "Snooze 10 min"),
        () -> {
          Reminder.schedule(c, System.currentTimeMillis() + 600000, msg);
          close();
        });
  }
}

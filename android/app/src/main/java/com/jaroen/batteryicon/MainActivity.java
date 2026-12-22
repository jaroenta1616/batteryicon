package com.jaroen.batteryicon;

import android.app.*;
import android.content.*;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.widget.*;

public class MainActivity extends Activity {
  LinearLayout l;
  android.content.SharedPreferences prefs;
  LinearLayout home;
  Runnable updateFaces = () -> {};
  java.util.HashSet<String> keys;

  String tr(String th, String en) {
    return Ui.t(this, th, en);
  }

  Vault vault() {
    return (Vault) getApplication();
  }

  void toast(String text) {
    Toast.makeText(this, text, 1).show();
  }

  int dp(int v) {
    return Math.round(v * getResources().getDisplayMetrics().density);
  }

  void heading(String title) {
    l = home;
    LinearLayout section = new LinearLayout(this);
    section.setOrientation(1);
    section.setPadding(dp(14), dp(8), dp(14), dp(16));
    section.setBackgroundColor(Ui.dark(this) ? 0xff38252c : 0xfffffbf3);
    section.setVisibility(android.view.View.GONE);
    button(title, () -> {});
    Button header = (Button) home.getChildAt(home.getChildCount() - 1);
    header.setText("＋   " + title);
    header.setGravity(android.view.Gravity.START | android.view.Gravity.CENTER_VERTICAL);
    header.setOnClickListener(
        v -> {
          boolean show = section.getVisibility() != 0;
          section.setVisibility(show ? 0 : 8);
          header.setText((show ? "−   " : "＋   ") + title);
        });
    home.addView(section);
    l = section;
    keys = new java.util.HashSet<>();
    java.util.Set<String> group = keys;
    if (title.equals("Appearance & position") || title.equals("รูปลักษณ์และตำแหน่ง"))
      java.util.Collections.addAll(group, "mx", "my", "bx", "by");
    if (title.equals("Enable tools") || title.equals("เปิดหรือปิดเครื่องมือ")) {

      group.add("favorite");
    }
    Button reset = new Button(this);
    reset.setText(tr("คืนค่าเฉพาะหมวดนี้", "Reset category"));
    reset.setAllCaps(false);
    reset.setOnClickListener(
        v ->
            confirm(
                () -> {
                  SharedPreferences.Editor ed = prefs.edit();
                  for (String k : group) ed.remove(k);
                  ed.apply();
                  recreate();
                }));
    home.post(
        () -> {
          if (!group.isEmpty()) section.addView(reset);
        });
  }

  void confirm(Runnable action) {
    new AlertDialog.Builder(this)
        .setMessage(tr("ยืนยันการเปลี่ยนข้อมูลเดิมหรือไม่", "Replace current data?"))
        .setPositiveButton(android.R.string.ok, (d, w) -> action.run())
        .setNegativeButton(android.R.string.cancel, null)
        .show();
  }

  void info(String text) {
    TextView t = new TextView(this);
    t.setText(text);
    t.setTextSize(16);
    t.setPadding(0, dp(8), 0, dp(8));
    l.addView(t);
  }

  void pickTree(int code) {
    startActivityForResult(
        new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE)
            .putExtra(
                android.provider.DocumentsContract.EXTRA_INITIAL_URI,
                android.provider.DocumentsContract.buildDocumentUri(
                    "com.android.externalstorage.documents", "primary:Documents")),
        code);
  }

  void extraResult(int r, Intent data) {
    try {
      Uri u = data.getData();
      if (r == 51) {
        String text =
            data.getStringArrayListExtra(android.speech.RecognizerIntent.EXTRA_RESULTS).get(0);
        EditText edit = new EditText(this);
        edit.setText(text);
        new AlertDialog.Builder(this)
            .setTitle(tr("โน้ตเสียง", "Voice note"))
            .setView(edit)
            .setPositiveButton(
                android.R.string.ok,
                (d, w) -> {
                  try {
                    String value = edit.getText().toString().trim();
                    if (value.isEmpty()) return;
                    org.json.JSONArray a =
                        new org.json.JSONArray(vault().data.getString("notes", "[]"));
                    a.put(
                        new org.json.JSONObject()
                            .put("uuid", java.util.UUID.randomUUID().toString())
                            .put("title", value.substring(0, Math.min(36, value.length())))
                            .put("body", value));
                    vault().data.edit().putString("notes", a.toString()).apply();
                    recreate();
                  } catch (Exception e) {
                    toast("Save failed");
                  }
                })
            .setNegativeButton(android.R.string.cancel, null)
            .show();
        return;
      }
      if (r == 52 || r == 53) localOnly(u);
      if (r == 52) {
        vault().write(u, vault().config().toString().getBytes("UTF-8"));
        toast(tr("ส่งออกแล้ว", "Exported"));
        return;
      }
      if (r == 53) {
        org.json.JSONObject cfg = new org.json.JSONObject(new String(vault().read(u), "UTF-8"));
        Vault.validate(cfg);
        for (String key : new String[] {"favorite", "profile"})
          cfg.put(key, prefs.getString(key, ""));
        Vault.replace(prefs, cfg);
        recreate();
        return;
      }
      Vault.root(u);
      getContentResolver().takePersistableUriPermission(u, data.getFlags() & 3);
      if (r == 50) {
        if (android.provider.DocumentsContract.getTreeDocumentId(u).split("/").length > 2)
          throw new Exception("Choose Documents");
        if (!u.toString().equals(vault().state.getString("tree", "")))
          vault().state.edit().remove("copies").apply();
        vault().state.edit().putString("tree", u.toString()).apply();
        vault().changed();
        recreate();
      }
      if (r == 54)
        confirm(
            () -> {
              boolean running = BatteryService.running;
              if (running) stopService(new Intent(this, BatteryService.class));
              vault()
                  .worker
                  .execute(
                      () -> {
                        try {
                          vault().restore(u);
                          runOnUiThread(
                              () -> {
                                toast(
                                    tr(
                                        "กู้คืนแล้ว โปรดเลือกโฟลเดอร์สำรองอีกครั้ง",
                                        "Restored. Select backup folder again."));
                                recreate();
                              });
                        } catch (Exception e) {
                          runOnUiThread(() -> toast("Restore failed • " + e.getMessage()));
                        } finally {
                          if (running)
                            runOnUiThread(
                                () ->
                                    startForegroundService(new Intent(this, BatteryService.class)));
                        }
                      });
            });
    } catch (Exception e) {
      toast("KomJiw • " + e.getMessage());
    }
  }

  void voice() {
    try {
      startActivityForResult(
          new Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
              .putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL, "free_form")
              .putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE, tr("th-TH", "en-US"))
              .putExtra(android.speech.RecognizerIntent.EXTRA_PREFER_OFFLINE, true),
          51);
    } catch (Exception ex) {
      toast(tr("ไม่พบระบบรับเสียง", "Speech recognition unavailable"));
    }
  }

  void favorite() {
    android.content.pm.PackageManager pm = getPackageManager();
    java.util.List<android.content.pm.ResolveInfo> list =
        pm.queryIntentActivities(
            new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0);
    list.sort(new android.content.pm.ResolveInfo.DisplayNameComparator(pm));
    String[] names = new String[list.size()];
    for (int i = 0; i < names.length; i++) names[i] = list.get(i).loadLabel(pm).toString();
    new AlertDialog.Builder(this)
        .setItems(
            names,
            (d, i) -> {
              prefs.edit().putString("favorite", list.get(i).activityInfo.packageName).apply();
              toast(names[i]);
            })
        .show();
  }

  void time(String key, int def, String title) {
    keys.add(key);
    int n = prefs.getInt(key, def);
    button(
        title + String.format(java.util.Locale.US, "  %02d:%02d", n / 60, n % 60),
        () ->
            new TimePickerDialog(
                    this,
                    (v, h, m) -> {
                      prefs.edit().putInt(key, h * 60 + m).apply();
                      recreate();
                    },
                    n / 60,
                    n % 60,
                    true)
                .show());
  }

  LinearLayout summary;
  final Runnable updateSummary =
      new Runnable() {
        public void run() {
          if (summary == null) return;
          LinearLayout before = l;
          l = summary;
          summary.removeAllViews();
          today();
          Ui.style(summary);
          l = before;
          summary.postDelayed(this, 15000);
        }
      };

  protected void onResume() {
    super.onResume();
    if (summary != null) {
      summary.removeCallbacks(updateSummary);
      updateSummary.run();
    }
  }

  protected void onPause() {
    if (summary != null) summary.removeCallbacks(updateSummary);
    super.onPause();
  }

  void today() {
    SharedPreferences st = getSharedPreferences("stats", 0);
    boolean current = java.time.LocalDate.now().toString().equals(st.getString("date", ""));
    int pending = 0;
    for (String k : vault().data.getAll().keySet()) if (k.startsWith("alarm_")) pending++;
    info(
        tr("วันนี้  •  หน้าจอ ", "Today  •  Screen ")
            + (current ? st.getLong("active", 0) / 60000 : 0)
            + tr(" นาที   ห่วงใย ", " min   Care ")
            + (current ? st.getInt("count", 0) : 0)
            + tr(" ครั้ง", " prompts")
            + "\n"
            + tr("เตือนที่รออยู่ ", "Pending reminders ")
            + pending);
    if (BatteryService.chargeStart > 0 && prefs.getBoolean("duration", true)) {
      Chronometer ch = new Chronometer(this);
      ch.setFormat(tr("ชาร์จแล้ว %s", "Charging %s"));
      ch.setOnChronometerTickListener(
          v -> {
            boolean show = BatteryService.chargeStart > 0 && prefs.getBoolean("duration", true);
            v.setAlpha(show ? 1f : 0f);
            if (show && v.getBase() != BatteryService.chargeStart)
              v.setBase(BatteryService.chargeStart);
          });
      ch.start();
      l.addView(ch);
    }
  }

  void menuSetupButton() {
    String title = tr("ตั้งค่าเมนูโคมจิ๋ว", "Menu setup");
    String detail =
        tr(
            "เพิ่มลิงก์ URL, Web App, แอปโปรด และจัดเมนูย่อย",
            "Add URLs, web apps, favorite apps and folders");
    android.text.SpannableString text = new android.text.SpannableString(title + "\n" + detail);
    text.setSpan(
        new android.text.style.StyleSpan(android.graphics.Typeface.BOLD),
        0,
        title.length(),
        android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
    text.setSpan(
        new android.text.style.RelativeSizeSpan(.76f),
        title.length() + 1,
        text.length(),
        android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
    Button setup = new Button(this);
    setup.setAllCaps(false);
    setup.setText(text);
    setup.setTextSize(18);
    setup.setTextColor(0xff591326);
    setup.setGravity(android.view.Gravity.START | android.view.Gravity.CENTER_VERTICAL);
    setup.setBackgroundResource(R.drawable.menu_button);
    setup.setBackgroundTintList(null);
    setup.setCompoundDrawablesRelativeWithIntrinsicBounds(
        R.drawable.menu_setup, 0, R.drawable.open_setup, 0);
    setup.setCompoundDrawablePadding(dp(10));
    setup.setMinHeight(dp(76));
    setup.setElevation(dp(3));
    setup.setPadding(dp(14), dp(12), dp(12), dp(12));
    setup.setOnClickListener(v -> startActivity(new Intent(this, MenuAdmin.class)));
    LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
    params.setMargins(dp(3), dp(10), dp(3), dp(12));
    home.addView(setup, params);
  }

  void button(String title, Runnable r) {
    Button b = new Button(this);
    b.setText(title);
    b.setAllCaps(false);
    b.setTextColor(0xffffe5a0);
    android.graphics.drawable.GradientDrawable bg =
        new android.graphics.drawable.GradientDrawable();
    bg.setColor(0xff801e2e);
    bg.setCornerRadius(dp(12));
    b.setMinHeight(dp(48));
    b.setPadding(dp(10), dp(8), dp(10), dp(8));
    b.setBackground(bg);
    LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(-1, -2);
    if (l.getOrientation() == 0) {
      bl.width = 0;
      bl.weight = 1;
      bl.height = -1;
    }
    bl.setMargins(dp(3), dp(4), dp(3), dp(4));
    b.setLayoutParams(bl);
    l.addView(b);
    b.setOnClickListener(v -> r.run());
  }

  void slider(String title, String key, int min, int max, int def) {
    keys.add(key);
    TextView t = new TextView(this);
    l.addView(t);
    SeekBar b = new SeekBar(this);
    b.setMax(max - min);
    b.setProgress(prefs.getInt(key, def) - min);
    t.setText(title + " " + (b.getProgress() + min));
    l.addView(b);
    b.setOnSeekBarChangeListener(
        new SeekBar.OnSeekBarChangeListener() {
          public void onProgressChanged(SeekBar s, int p, boolean u) {
            t.setText(title + " " + (p + min));
            prefs.edit().putInt(key, p + min).apply();
            updateFaces.run();
          }

          public void onStartTrackingTouch(SeekBar s) {}

          public void onStopTrackingTouch(SeekBar s) {}
        });
  }

  void option(String label, String key, boolean def) {
    keys.add(key);
    Switch s = new Switch(this);
    s.setText(label);
    s.setMinHeight(dp(48));
    s.setChecked(prefs.getBoolean(key, def));
    l.addView(s);
    s.setOnCheckedChangeListener(
        (v, c) -> {
          prefs.edit().putBoolean(key, c).apply();
          updateFaces.run();
        });
  }

  protected void onActivityResult(int r, int c, Intent data) {
    super.onActivityResult(r, c, data);
    if (c != RESULT_OK || data == null) return;
    if (r >= 50) {
      extraResult(r, data);
      return;
    }
    if (r == 43 || r == 44) {
      backup(data.getData(), r == 44);
      return;
    }
    if (r != 42) return;
    try (java.util.zip.ZipInputStream z =
        new java.util.zip.ZipInputStream(getContentResolver().openInputStream(data.getData()))) {
      java.util.zip.ZipEntry e;
      int count = 0;
      while ((e = z.getNextEntry()) != null) {
        String n = e.getName();
        if (n.matches("[0-4]\\.png")) {
          android.graphics.Bitmap b = android.graphics.BitmapFactory.decodeStream(z);
          if (b == null) throw new java.io.IOException();
          try (java.io.FileOutputStream o = openFileOutput(n, MODE_PRIVATE)) {
            b.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, o);
          }
          Mascot.invalidate();
          count++;
          vault().changed();
        }
        z.closeEntry();
      }
      Toast.makeText(
              this,
              Ui.t(this, "นำเข้าภาพ ", "Imported ") + count + Ui.t(this, " รูป", " images"),
              1)
          .show();
      if (BatteryService.running) {
        stopService(new Intent(this, BatteryService.class));
        startForegroundService(new Intent(this, BatteryService.class));
      }
      if (count > 0) recreate();
    } catch (Exception e) {
      Toast.makeText(this, Ui.t(this, "นำเข้าไม่สำเร็จ", "Import failed"), 1).show();
    }
  }

  void localOnly(Uri u) throws Exception {
    if (!"com.android.externalstorage.documents".equals(u.getAuthority()))
      throw new Exception(tr("เลือกพื้นที่จัดเก็บภายใน", "Choose local storage"));
  }

  void backup(Uri uri, boolean restore) {
    try {
      localOnly(uri);
      if (!restore) {
        org.json.JSONObject root = new org.json.JSONObject();
        for (String group : new String[] {"lantern", "tools"})
          root.put(group, new org.json.JSONObject(getSharedPreferences(group, 0).getAll()));
        for (int i = 0; i < 5; i++) {
          java.io.File f = new java.io.File(getFilesDir(), i + ".png");
          if (f.exists())
            root.put(
                i + ".png",
                android.util.Base64.encodeToString(
                    java.nio.file.Files.readAllBytes(f.toPath()), android.util.Base64.NO_WRAP));
        }
        try (java.io.OutputStream o = getContentResolver().openOutputStream(uri, "wt")) {
          o.write(root.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
        }
      } else {
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        try (java.io.InputStream in = getContentResolver().openInputStream(uri)) {
          byte[] buf = new byte[8192];
          int n;
          while ((n = in.read(buf)) != -1) {
            out.write(buf, 0, n);
            if (out.size() > 50000000) throw new java.io.IOException();
          }
        }
        org.json.JSONObject root = new org.json.JSONObject(out.toString("UTF-8"));
        root.getJSONObject("tools");
        Vault.validate(root.getJSONObject("lantern"));
        Vault.validateData(root.getJSONObject("tools"));
        Reminder.clearPending(this);
        for (String group : new String[] {"lantern", "tools"}) {
          org.json.JSONObject obj = root.getJSONObject(group);
          android.content.SharedPreferences.Editor ed =
              getSharedPreferences(group, 0).edit().clear();
          java.util.Iterator<String> keys = obj.keys();
          while (keys.hasNext()) {
            String k = keys.next();
            Object v = obj.get(k);
            if (v instanceof Boolean) ed.putBoolean(k, (Boolean) v);
            else if (v instanceof Integer) ed.putInt(k, (Integer) v);
            else if (v instanceof Long) ed.putLong(k, (Long) v);
            else if (v instanceof String) ed.putString(k, (String) v);
          }
          ed.commit();
        }
        Reminder.restore(this);
        for (int i = 0; i < 5; i++) {
          String k = i + ".png";
          if (root.has(k))
            try (java.io.FileOutputStream o = openFileOutput(k, MODE_PRIVATE)) {
              o.write(android.util.Base64.decode(root.getString(k), android.util.Base64.DEFAULT));
            }
        }
        Mascot.invalidate();
        if (BatteryService.running) {
          stopService(new Intent(this, BatteryService.class));
          startForegroundService(new Intent(this, BatteryService.class));
        }
        recreate();
      }
      Toast.makeText(
              this,
              restore ? Ui.t(this, "กู้คืนแล้ว", "Restored") : Ui.t(this, "สำรองแล้ว", "Saved"),
              1)
          .show();
    } catch (Exception e) {
      Toast.makeText(this, Ui.t(this, "ไม่สำเร็จ: ", "Failed • ") + e.getMessage(), 1).show();
    }
  }

  void pickBackup(boolean restore) {
    Intent i = new Intent(restore ? Intent.ACTION_OPEN_DOCUMENT : Intent.ACTION_CREATE_DOCUMENT);
    i.putExtra(Intent.EXTRA_LOCAL_ONLY, true);
    i.setType("application/json");
    i.addCategory(Intent.CATEGORY_OPENABLE);
    if (!restore) i.putExtra(Intent.EXTRA_TITLE, "KomJiw-backup.json");
    startActivityForResult(i, restore ? 44 : 43);
  }

  public void onCreate(Bundle b) {
    super.onCreate(b);
    prefs = getSharedPreferences("lantern", 0);
    setTheme(
        Ui.dark(this)
            ? android.R.style.Theme_Material_NoActionBar
            : android.R.style.Theme_Material_Light_NoActionBar);
    ScrollView sc = new ScrollView(this);
    l = new LinearLayout(this);
    l.setOrientation(1);
    home = l;
    sc.setFillViewport(true);
    l.setBackgroundColor(Ui.dark(this) ? 0xff21151b : 0xfffff5e5);
    int pad = Math.max(dp(14), (getResources().getDisplayMetrics().widthPixels - dp(700)) / 2);
    l.setPadding(pad, dp(18), pad, dp(28));
    sc.addView(l);
    setContentView(sc);
    getWindow().setStatusBarColor(0xff801e2e);
    getWindow().setNavigationBarColor(0xff801e2e);
    LinearLayout hero = new LinearLayout(this);
    hero.setGravity(16);
    hero.setPadding(dp(16), dp(20), dp(16), dp(20));
    android.graphics.drawable.GradientDrawable bg =
        new android.graphics.drawable.GradientDrawable(
            android.graphics.drawable.GradientDrawable.Orientation.TL_BR,
            new int[] {0xff581326, 0xff9b3040});
    bg.setCornerRadius(dp(22));
    hero.setBackground(bg);
    ImageView icon = new ImageView(this);
    icon.setImageBitmap(Mascot.get(this, 0));
    hero.addView(icon, new LinearLayout.LayoutParams(dp(60), dp(80)));
    TextView title = new TextView(this);
    title.setPadding(dp(14), 0, 0, 0);
    title.setTextSize(21);
    String version = "";
    try {
      version = getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
    } catch (Exception ignored) {
    }
    title.setText("KomJiw  •  v" + version + "\n" + tr("ผู้ช่วยตัวจิ๋วของคุณ", "Your companion"));
    hero.addView(title);
    l.addView(hero);
    summary = new LinearLayout(this);
    summary.setOrientation(1);
    home.addView(summary);
    int columns = getResources().getConfiguration().screenWidthDp >= 600 ? 4 : 2;
    l = new LinearLayout(this);
    home.addView(l);
    button(
        Ui.t(this, "เปิดโคม", "Start lantern"),
        () -> {
          if (Settings.canDrawOverlays(this))
            startForegroundService(new Intent(this, BatteryService.class));
          else
            Toast.makeText(this, Ui.t(this, "กรุณาอนุญาตก่อน", "Grant overlay permission first"), 0)
                .show();
        });
    button(
        Ui.t(this, "ซ่อน / แสดง", "Hide / show"),
        () -> {
          if (Settings.canDrawOverlays(this))
            startForegroundService(new Intent(this, BatteryService.class).setAction("toggle"));
        });
    if (columns == 2) {
      l = new LinearLayout(this);
      home.addView(l);
    }
    button(
        Ui.t(this, "ปิดโคม", "Stop lantern"),
        () -> stopService(new Intent(this, BatteryService.class)));
    button(
        Ui.t(this, "เครื่องมือ", "Open tools"),
        () -> {
          if (BatteryService.tools != null) BatteryService.tools.menu();
          else
            Toast.makeText(this, Ui.t(this, "เปิดโคมจิ๋วก่อน", "Start the lantern first"), 0)
                .show();
        });
    l = home;
    menuSetupButton();
    Faces.picker(this);
    heading(tr("การแตะและเครื่องมือทั้งหมด", "Gestures & all tools"));
    option(tr("แสดงเป็นวงกลม • ปิดเพื่อใช้ตาราง", "Wheel • turn off for grid"), "radial", true);
    option(tr("แตะสองครั้งเปิดรายการโปรด", "Double tap for favorite"), "doubleTap", true);
    info(
        tr(
            "แตะโคมเพื่อเปิดเมนู กดค้างเพื่อตั้งค่า เลือก ★"
                + " ในหน้าตั้งค่าเมนูโคมจิ๋วเพื่อเปิดด้วยการแตะสองครั้ง",
            "Tap for menu, hold for setup. Assign ★ under Menu setup for double tap."));
    button(
        tr("เครื่องมือทั้งหมด", "All tools"),
        () -> {
          if (BatteryService.tools != null) BatteryService.tools.extras();
          else toast(tr("เปิดโคมก่อน", "Start the lantern first"));
        });
    heading(tr("วงแบตและนาฬิกา", "Battery ring & clock"));
    info(tr("แบบวงแหวน มินิมอล และครบถ้วน", "Ring, Minimal and Full"));
    slider(tr("ความหนาวงแบต", "Ring thickness"), "stroke", 1, 6, 3);
    slider(tr("ความชัดวงแบต (%)", "Ring opacity (%)"), "ringAlpha", 0, 100, 100);
    option(tr("ใช้สีทองแทนสีตามระดับแบต", "Always use gold"), "gold", false);
    option(tr("แสงวิ่งรอบวงขณะชาร์จ", "Charging animation"), "pulseRing", true);
    info(tr("นาฬิกาแบบวงแหวนและครบถ้วน", "Clock for Ring and Full"));
    option(tr("เวลาแบบ 12 ชั่วโมง", "12-hour clock"), "twelve", false);
    option(tr("แสดงวินาที", "Show seconds"), "seconds", false);
    option(tr("ดั้งเดิม • สลับแบตกับเวลา", "Classic • alternate battery and clock"), "clock", true);
    heading(Ui.t(this, "รูปลักษณ์และตำแหน่ง", "Appearance & position"));
    slider(Ui.t(this, "ความชัดของโคม (%)", "Lantern opacity (%)"), "opacity", 10, 100, 100);
    slider(Ui.t(this, "ขนาดตอนนอน (%)", "Sleep size (%)"), "sleepSize", 30, 100, 65);
    slider(Ui.t(this, "ความเข้มรัศมีชาร์จ (%)", "Charging glow (%)"), "glow", 0, 100, 80);
    slider(Ui.t(this, "ความชัดของป้าย (%)", "Badge opacity (%)"), "badgeOpacity", 10, 100, 100);
    slider(Ui.t(this, "ขนาดโคม (%)", "Size (%)"), "size", 50, 240, 150);
    slider(Ui.t(this, "ระยะห่างจากขอบขวา", "Right margin"), "offset", 3, 120, 3);
    slider(Ui.t(this, "ขนาดป้าย (%)", "Badge size (%)"), "badgeSize", 30, 150, 60);
    option(Ui.t(this, "ล็อกตำแหน่ง", "Lock position"), "lockPos", false);
    option(Ui.t(this, "ให้ป้ายตามตัวโคม", "Move badge with lantern"), "followBadge", true);
    info(
        tr(
            "แบบวงแหวนและครบถ้วนจะวางเวลาใต้โคม ปิด “ให้ป้ายตามตัวโคม” เพื่อลากเวลาไปวางแยก",
            "Ring and Full place the clock below the lantern. Turn off Move badge with lantern to"
                + " drag it separately."));
    button(
        Ui.t(this, "คืนตำแหน่งเริ่มต้น", "Reset position"),
        () -> {
          prefs.edit().remove("mx").remove("my").remove("bx").remove("by").apply();
          if (BatteryService.running) {
            stopService(new Intent(this, BatteryService.class));
            startForegroundService(new Intent(this, BatteryService.class));
          }
        });
    button(
        Ui.t(this, "นำเข้าชุดภาพ HD (ZIP)", "Import HD images (ZIP)"),
        () -> {
          Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
          i.setType("*/*");
          i.addCategory(Intent.CATEGORY_OPENABLE);
          startActivityForResult(i, 42);
        });

    heading(Ui.t(this, "พฤติกรรมและเอฟเฟกต์", "Behaviour & effects"));

    option(Ui.t(this, "นอนตอนกลางคืน", "Night mode"), "night", true);
    option(Ui.t(this, "ทักทายเมื่อเปิดหน้าจอ", "Screen greeting"), "greet", true);
    option(Ui.t(this, "เขย่าเปลี่ยนท่า", "Shake to change pose"), "shake", true);
    option(Ui.t(this, "เตือนแบตเตอรี่ร้อน", "Heat warning"), "heat", true);
    keys.add("swing");
    Switch sw = new Switch(this);
    sw.setText(Ui.t(this, "โคมแกว่งเบา ๆ", "Gentle swing"));
    sw.setChecked(prefs.getBoolean("swing", false));
    l.addView(sw);
    sw.setOnCheckedChangeListener((v, c) -> prefs.edit().putBoolean("swing", c).apply());
    heading(tr("หน้าจอและภาษา", "Display & language"));
    keys.add("theme");
    keys.add("english");
    button(
        tr("ภาษาไทย → English", "English → ภาษาไทย"),
        () -> {
          prefs.edit().putBoolean("english", !prefs.getBoolean("english", false)).apply();
          recreate();
        });
    String[] modes = {tr("ตามระบบ", "System"), tr("สว่าง", "Light"), tr("มืด", "Dark")};
    for (int i = 0; i < 3; i++) {
      int mode = i;
      button(
          (prefs.getInt("theme", 0) == i ? "✓  " : "") + modes[i],
          () -> {
            prefs.edit().putInt("theme", mode).apply();
            recreate();
          });
    }
    heading(Ui.t(this, "เริ่มใช้งานและสิทธิ์", "Permissions"));
    if (Build.VERSION.SDK_INT >= 31)
      button(
          Ui.t(this, "อนุญาตเตือนตรงเวลา", "Exact alarms"),
          () -> {
            try {
              startActivity(
                  new Intent(
                      Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                      Uri.parse("package:" + getPackageName())));
            } catch (Exception e) {
            }
          });
    button(
        Ui.t(this, "อนุญาตแสดงทับแอปอื่น", "Display over apps"),
        () ->
            startActivity(
                new Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:" + getPackageName()))));
    if (Build.VERSION.SDK_INT >= 33)
      button(
          Ui.t(this, "อนุญาตการแจ้งเตือน", "Notifications"),
          () ->
              startActivity(
                  new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                      .putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName())));
    if (Build.VERSION.SDK_INT >= 33)
      button(
          Ui.t(this, "เพิ่มปุ่มโคมไฟในแผงตั้งค่าด่วน", "Add Quick Settings tile"),
          () ->
              getSystemService(StatusBarManager.class)
                  .requestAddTileService(
                      new ComponentName(this, LanternTile.class),
                      Ui.t(this, "โคมไฟ", "Lantern"),
                      android.graphics.drawable.Icon.createWithResource(
                          this, android.R.drawable.ic_lock_idle_charging),
                      getMainExecutor(),
                      result ->
                          Toast.makeText(
                                  this,
                                  Ui.t(
                                      this,
                                      "หากไม่พบปุ่ม ให้แก้ไขแผงตั้งค่าด่วน",
                                      "Edit Quick Settings if missing"),
                                  0)
                              .show()));
    heading(Ui.t(this, "โคมจิ๋วห่วงใย", "Care"));
    option(Ui.t(this, "เปิดระบบห่วงใย", "Enable care"), "care", true);
    slider(tr("พักหน้าจอทุก (นาที)", "Screen break (min)"), "careMinutes", 15, 60, 30);
    option(Ui.t(this, "เตือนพักสายตา", "Eye break"), "careEyes", true);
    option(Ui.t(this, "เตือนดื่มน้ำ", "Water"), "careWater", true);
    option(Ui.t(this, "เตือนยืดเส้นยืดสาย", "Stretch"), "careWalk", true);
    for (String k : new String[] {"careWater", "careWalk", "careEyes"})
      slider(
          k.equals("careWater")
              ? tr("ดื่มน้ำ (นาที)", "Water (min)")
              : k.equals("careWalk")
                  ? tr("ยืดเส้น (นาที)", "Stretch (min)")
                  : tr("พักสายตา (นาที)", "Eyes (min)"),
          k + "Minutes",
          5,
          120,
          30);
    option(tr("พักหน้าจอ", "Screen break"), "screen", true);
    slider(tr("พักเพื่อเริ่มใหม่ (นาที)", "Rest to reset (min)"), "rest", 1, 30, 5);
    option(tr("มื้ออาหาร", "Meal"), "meal", false);
    time("mealTime", 720, tr("เวลามื้ออาหาร", "Meal time"));
    option(tr("เข้านอน", "Bedtime"), "bed", false);
    time("bedTime", 1320, tr("เวลาเข้านอน", "Bedtime"));
    option(tr("เสียง", "Sound"), "sound", false);
    option(tr("สั่น", "Vibrate"), "vibrate", false);
    heading(Ui.t(this, "เปิดหรือปิดเครื่องมือ", "Enable tools"));
    option(Ui.t(this, "ซ่อนชั่วคราว", "Timed hide"), "menuHide", true);
    option(Ui.t(this, "นาฬิกาจับเวลา", "Stopwatch"), "menuWatch", true);
    option(Ui.t(this, "ปฏิทิน", "Calendar"), "menuCalendar", true);
    option(tr("ใช้ปฏิทินในโคมจิ๋ว", "Use built-in calendar"), "localCalendar", false);
    info(
        tr(
            "เปิดตัวเลือกนี้หากแตะปฏิทินแล้วแอปของเครื่องไม่เปิด",
            "Turn this on if your device calendar does not open."));
    option(Ui.t(this, "ความสว่าง", "Brightness"), "menuBrightness", true);
    option(Ui.t(this, "รายการสิ่งที่ต้องทำ", "Tasks"), "menuTodo", true);
    option(Ui.t(this, "โน้ต", "Notes"), "menuNotes", true);
    option(Ui.t(this, "เครื่องคิดเลข", "Calculator"), "menuCalc", true);
    option(Ui.t(this, "ตั้งเตือน", "Reminders"), "menuReminder", true);
    option(Ui.t(this, "นับถอยหลัง", "Countdown"), "menuTimer", true);
    option(Ui.t(this, "ความโปร่งใส", "Opacity"), "menuOpacity", true);
    option(tr("แอปโปรด", "Favorite app"), "menuFavorite", true);
    button(tr("เลือกแอปในเครื่อง", "Choose installed app"), this::favorite);
    button(
        tr("＋ เพิ่มลิงก์ URL / Web App", "＋ Add URL / Web App"),
        () -> startActivity(new Intent(this, MenuAdmin.class).putExtra("addWeb", true)));
    option(tr("ไฟฉาย", "Flashlight"), "menuTorch", true);
    option(tr("โน้ตเสียง", "Voice notes"), "menuVoice", true);
    heading(tr("แบตเตอรี่", "Battery"));
    slider(tr("อุณหภูมิเตือน (°C)", "Heat alert (°C)"), "heatTarget", 35, 50, 42);
    option(tr("แสดงเวลาชาร์จ", "Show charging duration"), "duration", true);
    option(Ui.t(this, "เตือนระดับแบตเตอรี่", "Charging alert"), "chargeAlert", true);
    slider(
        Ui.t(this, "ระดับชาร์จที่ต้องการ (%)", "Charge target (%)"), "chargeTarget", 50, 100, 80);
    option(Ui.t(this, "เตือนแบตต่ำ", "Low battery alert"), "lowAlert", true);
    slider(Ui.t(this, "ระดับแบตต่ำ (%)", "Low target (%)"), "lowTarget", 5, 40, 20);
    heading(Ui.t(this, "สำรองข้อมูลในเครื่อง", "Local backup"));
    info(
        (vault().state.contains("tree") ? "ON • " : "OFF • ")
            + vault().state.getString("status", "Documents / KomJiw Notes"));
    button(
        tr("เปิดสำรองอัตโนมัติ • เลือก Documents", "Enable auto backup • choose Documents"),
        () -> pickTree(50));
    button(
        tr("ปิดสำรองอัตโนมัติ", "Disable automatic backup"),
        () -> {
          vault().state.edit().remove("tree").apply();
          recreate();
        });
    button(tr("กู้คืน • เลือกโฟลเดอร์วันที่", "Restore • choose dated folder"), () -> pickTree(54));
    button(
        tr("ส่งออกเฉพาะการตั้งค่า", "Export settings only"),
        () ->
            startActivityForResult(
                new Intent(Intent.ACTION_CREATE_DOCUMENT)
                    .putExtra(Intent.EXTRA_LOCAL_ONLY, true)
                    .setType("application/json")
                    .putExtra(Intent.EXTRA_TITLE, "settings.json"),
                52));
    button(
        tr("นำเข้าการตั้งค่า", "Import settings"),
        () ->
            confirm(
                () ->
                    startActivityForResult(
                        new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("application/json"), 53)));
    button(Ui.t(this, "สำรองข้อมูล", "Export full archive"), () -> pickBackup(false));
    button(
        Ui.t(this, "กู้คืนข้อมูล", "Restore archive"),
        () ->
            new AlertDialog.Builder(this)
                .setMessage(Ui.t(this, "ข้อมูลปัจจุบันจะถูกแทนที่", "Replace current data?"))
                .setPositiveButton(Ui.t(this, "กู้คืน", "Restore"), (d, w) -> pickBackup(true))
                .setNegativeButton(Ui.t(this, "ยกเลิก", "Cancel"), null)
                .show());
    heading(Ui.t(this, "โปรไฟล์", "Profiles"));
    option(
        tr("โฟกัส • งดทักทาย เขย่า และห่วงใย", "Focus • pause greetings, shake and care"),
        "focus",
        false);
    button(
        tr("บันทึกโปรไฟล์ส่วนตัว", "Save custom profile"),
        () -> {
          try {
            prefs.edit().putString("profile", vault().config().toString()).apply();
            toast("✓");
          } catch (Exception ignored) {
          }
        });
    button(
        tr("ใช้โปรไฟล์ส่วนตัว", "Apply custom profile"),
        () -> {
          try {
            org.json.JSONObject o = new org.json.JSONObject(prefs.getString("profile", ""));
            o.put("profile", prefs.getString("profile", ""));
            o.put("favorite", prefs.getString("favorite", ""));
            Vault.validate(o);
            Vault.replace(prefs, o);
            recreate();
          } catch (Exception e) {
            toast(tr("บันทึกก่อน", "Save a profile first"));
          }
        });
    button(
        Ui.t(this, "โหมดทำงาน", "Work"),
        () -> {
          prefs
              .edit()
              .putBoolean("shake", false)
              .putBoolean("greet", false)
              .putInt("opacity", 60)
              .apply();
          recreate();
        });
    button(
        Ui.t(this, "โหมดน่ารัก", "Cute"),
        () -> {
          prefs
              .edit()
              .putBoolean("shake", true)
              .putBoolean("greet", true)
              .putInt("opacity", 100)
              .apply();
          recreate();
        });
    button(
        Ui.t(this, "โหมดห่วงใย", "Care"),
        () -> {
          prefs.edit().putBoolean("care", true).putInt("careMinutes", 25).apply();
          recreate();
        });
    heading(Ui.t(this, "เกี่ยวกับและดาวน์โหลด", "About & downloads"));
    button(
        tr("แชร์ไฟล์ APK", "Share APK"),
        () ->
            startActivity(
                Intent.createChooser(
                    new Intent(Intent.ACTION_SEND)
                        .setType("application/vnd.android.package-archive")
                        .putExtra(Intent.EXTRA_STREAM, ApkProvider.APK)
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),
                    "KomJiw")));
    button(
        tr("คู่มือ", "Guide"),
        () ->
            startActivity(
                new Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse("https://jaroenta1616.github.io/batteryicon/#guide"))));
    button(
        Ui.t(this, "ดาวน์โหลด / อัปเดต", "Download / update"),
        () ->
            startActivity(
                new Intent(
                    Intent.ACTION_VIEW, Uri.parse("https://jaroenta1616.github.io/batteryicon/"))));
    button(
        Ui.t(this, "แชร์ลิงก์แอป", "Share link"),
        () ->
            startActivity(
                Intent.createChooser(
                    new Intent(Intent.ACTION_SEND)
                        .setType("text/plain")
                        .putExtra(Intent.EXTRA_TEXT, "https://jaroenta1616.github.io/batteryicon/"),
                    Ui.t(this, "แชร์โคมจิ๋ว", "Share KomJiw"))));
    TextView hint = new TextView(this);
    hint.setText(
        Ui.t(
            this,
            "แตะโคมเพื่อเปิดเครื่องมือ กดค้างเพื่อตั้งค่า",
            "Tap for tools • Hold for settings"));
    home.addView(hint);
    Ui.style(home);
    title.setTextColor(0xffffdf97);
    String action = getIntent().getAction();
    getIntent().setAction(null);
    if ("voice".equals(action) && prefs.getBoolean("menuVoice", true)) voice();
    if ("torchPermission".equals(action) && prefs.getBoolean("menuTorch", true))
      requestPermissions(new String[] {android.Manifest.permission.CAMERA}, 61);
  }
}

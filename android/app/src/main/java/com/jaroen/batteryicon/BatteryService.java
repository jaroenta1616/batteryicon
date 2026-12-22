package com.jaroen.batteryicon;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.os.*;
import android.provider.Settings;
import android.view.*;

public class BatteryService extends Service {
  static QuickTools tools;
  final Runnable singleTap =
      () -> {
        if (tools != null) tools.menu();
      };
  long lastTap;

  void tapped() {
    if (!pref().getBoolean("doubleTap", true)) {
      tools.menu();
      return;
    }
    long now = SystemClock.uptimeMillis();
    int delay = ViewConfiguration.getDoubleTapTimeout();
    timer.removeCallbacks(singleTap);
    if (lastTap > 0 && now - lastTap <= delay) {
      lastTap = 0;
      tools.favorite();
    } else {
      lastTap = now;
      timer.postDelayed(singleTap, delay);
    }
  }

  int screenW, screenH;
  android.hardware.display.DisplayManager dm;

  int[] screenSize() {
    if (Build.VERSION.SDK_INT >= 30) {
      WindowMetrics metrics = wm.getCurrentWindowMetrics();
      Rect r = metrics.getBounds();
      Insets bars =
          metrics
              .getWindowInsets()
              .getInsetsIgnoringVisibility(
                  WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
      return new int[] {r.width() - bars.left - bars.right, r.height() - bars.top - bars.bottom};
    }
    android.util.DisplayMetrics m = new android.util.DisplayMetrics();
    wm.getDefaultDisplay().getMetrics(m);
    return new int[] {m.widthPixels, m.heightPixels};
  }

  int edge(int pos, int oldSpan, int newSpan) {
    return pos <= oldSpan / 2
        ? Math.max(0, Math.min(pos, newSpan))
        : Math.max(0, Math.min(newSpan, newSpan - (oldSpan - pos)));
  }

  void rotateLayout() {
    if (icon == null || bp == null || !icon.isAttachedToWindow()) return;
    int[] n = screenSize();
    if (n[0] == screenW && n[1] == screenH) return;
    if (screenW > 0 && screenH > 0) {
      int x = lp.x, y = lp.y;
      lp.x = edge(x, Math.max(0, screenW - lp.width), Math.max(0, n[0] - lp.width));
      lp.y = edge(y, Math.max(0, screenH - lp.height), Math.max(0, n[1] - lp.height));
      if (pref().getBoolean("followBadge", true)) {
        bp.x += lp.x - x;
        bp.y += lp.y - y;
      } else {
        bp.x = edge(bp.x, Math.max(0, screenW - bp.width), Math.max(0, n[0] - bp.width));
        bp.y = edge(bp.y, Math.max(0, screenH - bp.height), Math.max(0, n[1] - bp.height));
      }
    }
    screenW = n[0];
    screenH = n[1];
    if (ringMode()) {
      badgeLayout();
      return;
    }
    clamp(lp);
    clamp(bp);
    wm.updateViewLayout(icon, lp);
    wm.updateViewLayout(badge, bp);
  }

  final Runnable rotationPoll =
      new Runnable() {
        public void run() {
          try {
            rotateLayout();
            if (ringMode() && ringScale() != lastScale) badgeLayout();
            if (icon != null) {
              badge.setAlpha(pref().getInt("badgeOpacity", 100) / 100f);
            }
            careTick();
          } catch (Exception e) {
          }
          timer.postDelayed(this, 350);
        }
      };
  long last, rest, continuous, hideUntil;
  static long chargeStart;
  android.widget.TextView bubble;

  void dismiss() {
    if (bubble != null && bubble.isAttachedToWindow()) wm.removeView(bubble);
    bubble = null;
  }

  void prompt(String msg) {
    boolean sound = pref().getBoolean("sound", false),
        vibrate = pref().getBoolean("vibrate", false);
    String channel = "care" + sound + vibrate;
    NotificationManager nm = getSystemService(NotificationManager.class);
    NotificationChannel ch =
        new NotificationChannel(
            channel, "KomJiw • " + channel, NotificationManager.IMPORTANCE_DEFAULT);
    if (!sound) ch.setSound(null, null);
    ch.enableVibration(vibrate);
    nm.createNotificationChannel(ch);
    nm.notify(
        81,
        new Notification.Builder(this, channel)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("KomJiw")
            .setContentText(msg)
            .setAutoCancel(true)
            .build());
    if (hidden) return;
    dismiss();
    bubble = new android.widget.TextView(this);
    bubble.setText(msg);
    bubble.setPadding(dp(12), dp(8), dp(12), dp(8));
    bubble.setBackgroundColor(0xff801e2e);
    Ui.style(bubble);
    bubble.setTextColor(0xffffe5a0);
    WindowManager.LayoutParams b =
        new WindowManager.LayoutParams(
            Math.min(dp(220), screenW),
            dp(72),
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
            PixelFormat.TRANSLUCENT);
    b.gravity = Gravity.TOP | Gravity.RIGHT;
    b.x = lp.x;
    b.y = lp.y + lp.height + b.height < screenH ? lp.y + lp.height : lp.y - b.height;
    clamp(b);
    wm.addView(bubble, b);
    View current = bubble;
    timer.postDelayed(
        () -> {
          if (current == bubble) dismiss();
        },
        7000);
  }

  final long[] due = new long[4];
  final int[] periods = new int[4];
  long unsaved;

  void careTick() {
    long now = SystemClock.elapsedRealtime();
    if (hideUntil > 0 && now >= hideUntil) returnOverlay.run();
    if (now - last < 1000) return;
    long delta = last == 0 ? 0 : now - last;
    last = now;
    boolean active =
        getSystemService(PowerManager.class).isInteractive()
            && !getSystemService(KeyguardManager.class).isKeyguardLocked();
    SharedPreferences stats = getSharedPreferences("stats", 0);
    java.time.LocalDateTime date = java.time.LocalDateTime.now();
    String day = date.toLocalDate().toString();
    if (!day.equals(stats.getString("date", "")))
      stats.edit().clear().putString("date", day).apply();
    if (!active) {
      if (rest == 0) rest = now;
      return;
    }
    if (rest != 0) {
      if (now - rest >= 60000L * pref().getInt("rest", 5)) {
        continuous = 0;
        java.util.Arrays.fill(due, 0);
      }
      rest = 0;
      delta = 0;
    }
    if (delta > 5000) delta = 0;
    continuous += delta;
    unsaved += delta;
    if (unsaved >= 15000) {
      stats.edit().putLong("active", stats.getLong("active", 0) + unsaved).apply();
      unsaved = 0;
    }
    if (!pref().getBoolean("care", true) || pref().getBoolean("focus", false)) return;
    StringBuilder msg = new StringBuilder();
    String[] types = {"screen", "careEyes", "careWater", "careWalk"};
    for (int i = 0; i < types.length; i++) {
      String key = types[i];
      int period = pref().getInt(i == 0 ? "careMinutes" : key + "Minutes", 30);
      if (due[i] == 0 || periods[i] != period) {
        periods[i] = period;
        due[i] = period * 60000L;
      }
      if (continuous >= due[i]) {
        due[i] = continuous + period * 60000L;
        if (pref().getBoolean(key, true))
          msg.append(
              new String[] {
                    Ui.t(this, "พักหน้าจอ ", "Screen break "),
                    Ui.t(this, "พักสายตา ", "Rest eyes "),
                    Ui.t(this, "ดื่มน้ำ ", "Water "),
                    Ui.t(this, "ยืดเส้น ", "Stretch ")
                  }
                  [i]);
      }
    }
    for (String k : new String[] {"meal", "bed"})
      if (pref().getBoolean(k, false)
          && date.getHour() * 60 + date.getMinute()
              >= pref().getInt(k + "Time", k.equals("meal") ? 720 : 1320)
          && date.getHour() * 60 + date.getMinute()
              < pref().getInt(k + "Time", k.equals("meal") ? 720 : 1320) + 15
          && !stats.contains(k)) {
        stats.edit().putBoolean(k, true).apply();
        msg.append(
            k.equals("meal")
                ? Ui.t(this, "เวลามื้ออาหาร", "Meal time")
                : Ui.t(this, "เวลาเข้านอน", "Bedtime"));
      }
    if (msg.length() > 0) {
      stats.edit().putInt("count", stats.getInt("count", 0) + 1).apply();
      prompt(msg.toString());
    }
  }

  SharedPreferences.OnSharedPreferenceChangeListener listener = (prefs, k) -> refresh(k);

  void refresh(String k) {
    if (icon == null || !icon.isAttachedToWindow()) return;
    int size = pref().getInt("size", 150);
    if (!ringMode()) {
      lp.width = dp(66 * size / 100f);
      lp.height = dp(88 * size / 100f);
    }
    if ("offset".equals(k) || !pref().contains("mx")) lp.x = dp(pref().getInt("offset", 3));
    if (!pref().contains("my")) lp.y = 0;
    if (!pref().contains("bx")) bp.x = lp.x + lp.width / 2 - bp.width / 2;
    if (!pref().contains("by")) bp.y = lp.y + lp.height;
    if (!ringMode()) {
      clamp(lp);
      wm.updateViewLayout(icon, lp);
    }
    badgeLayout();
    icon.invalidate();
    syncBadge();
    badge.invalidate();
    if ("chargeTarget".equals(k) || "chargeAlert".equals(k)) chargeWarned = false;
    if ("lowTarget".equals(k) || "lowAlert".equals(k)) lowWarned = false;
    if ("menuTorch".equals(k) && tools.lit != null) tools.torch();
    batteryWarnings();
  }

  WindowManager wm;
  View badge;
  WindowManager.LayoutParams bp;

  android.content.SharedPreferences pref() {
    return getSharedPreferences("lantern", 0);
  }

  void savePos() {
    pref()
        .edit()
        .putInt("mx", lp.x)
        .putInt("my", lp.y)
        .putInt("bx", bp.x)
        .putInt("by", bp.y)
        .apply();
  }

  void clamp(WindowManager.LayoutParams p) {
    int[] m = screenSize();
    p.x = Math.max(0, Math.min(p.x, m[0] - p.width));
    p.y = Math.max(0, Math.min(p.y, m[1] - p.height));
  }

  final RingLayout ringLayout = new RingLayout();
  float lastScale = 1;

  boolean ringMode() {
    return Faces.current(pref()) != Faces.CLASSIC;
  }

  float ringScale() {
    int hour = java.time.LocalTime.now().getHour();
    boolean night = pref().getBoolean("night", true) && (hour >= 22 || hour < 6);
    return RingLayout.scale(night, icon.charging, pref().getInt("sleepSize", 65));
  }

  void layoutRing() {
    int[] screen = screenSize();
    int mode = Faces.current(pref());
    lastScale = ringScale();
    int diameter = Math.max(dp(24), dp(66 * pref().getInt("size", 150) * lastScale / 100f));
    boolean mini = mode == Faces.MINI;
    boolean wide = pref().getBoolean("seconds", false) || pref().getBoolean("twelve", false);
    int h = mini ? 0 : Math.max(dp(12), dp(28 * pref().getInt("badgeSize", 60) * lastScale / 100f));
    int w = Math.round(h * ((wide ? 3.85f : 2.45f) + (mode == Faces.FULL ? 2.65f : 0)));
    boolean dock = pref().getBoolean("followBadge", true);
    ringLayout.arrange(
        screen[0], screen[1], diameter, lp.x, lp.y, w, h, bp.x, bp.y, mini ? 0 : dp(2), dock);
    lp.width = lp.height = ringLayout.side;
    lp.x = ringLayout.x;
    lp.y = ringLayout.y;
    if (!mini) {
      bp.x = ringLayout.clockX;
      bp.y = ringLayout.clockY;
      bp.width = ringLayout.clockW;
      bp.height = ringLayout.clockH;
    }
    if (icon.getParent() != null) wm.updateViewLayout(icon, lp);
    if (badge.isAttachedToWindow()) wm.updateViewLayout(badge, bp);
  }

  void badgeLayout() {
    if (ringMode()) {
      layoutRing();
      return;
    }
    int z = pref().getInt("badgeSize", 60);
    bp.width = dp(64 * z / 100f);
    if (!pref().contains("bx")) bp.x = lp.x + (lp.width - bp.width) / 2;
    bp.height = dp(28 * z / 100f);
    clamp(bp);
    if (badge.isAttachedToWindow()) wm.updateViewLayout(badge, bp);
  }

  void createBadge() {
    badge =
        new View(this) {
          Paint p = new Paint(3);

          protected void onDraw(Canvas c) {
            super.onDraw(c);
            if (icon == null) return;
            float w = getWidth(), h = getHeight();
            p.setStyle(Paint.Style.FILL);
            p.setColor(0xff861f2e);
            c.drawRoundRect(1, 1, w - 1, h - 1, h / 2, h / 2, p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(dp(1));
            p.setColor(0xffd9ad59);
            c.drawRoundRect(1, 1, w - 1, h - 1, h / 2, h / 2, p);
            p.setStyle(Paint.Style.FILL);
            p.setColor(0xffffe5a0);
            p.setTypeface(Typeface.DEFAULT_BOLD);
            p.setTextAlign(Paint.Align.CENTER);
            p.setTextSize(h * .56f);
            boolean clock =
                pref().getBoolean("clock", true) && SystemClock.uptimeMillis() / 5000 % 2 == 1;
            boolean hot =
                icon.temp >= 10 * pref().getInt("heatTarget", 42)
                    && pref().getBoolean("heat", true);
            String t =
                icon.alert
                    ? Ui.t(BatteryService.this, "สวัสดี", "Hello")
                    : hot
                        ? String.format(java.util.Locale.US, "%.1f°C", icon.temp / 10f)
                        : clock
                            ? new java.text.SimpleDateFormat("HH:mm", java.util.Locale.US)
                                .format(new java.util.Date())
                            : icon.percent + "%";
            if (ringMode()) t = Faces.badgeText(pref(), Faces.current(pref()), icon.temp);
            if (p.measureText(t) > w - 6)
              p.setTextSize(p.getTextSize() * (w - 6) / p.measureText(t));
            c.drawText(t, w / 2, h / 2 - (p.ascent() + p.descent()) / 2, p);
            if (isShown()) postInvalidateDelayed(500);
          }
        };
    bp =
        new WindowManager.LayoutParams(
            dp(38),
            dp(17),
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT);
    bp.gravity = Gravity.TOP | Gravity.RIGHT;
    bp.x = pref().getInt("bx", lp.x + lp.width / 2 - dp(19));
    bp.y = pref().getInt("by", lp.y + lp.height - dp(2));
    badgeLayout();
    wm.addView(badge, bp);
    badge.setOnTouchListener(
        new View.OnTouchListener() {
          float x, y;
          int ox, oy;

          public boolean onTouch(View v, MotionEvent e) {
            if (e.getAction() == 0) {
              x = e.getRawX();
              y = e.getRawY();
              ox = bp.x;
              oy = bp.y;
              return true;
            }
            if (e.getAction() == 2
                && !pref().getBoolean("lockPos", false)
                && (!ringMode() || !pref().getBoolean("followBadge", true))) {
              bp.x = ox - (int) (e.getRawX() - x);
              bp.y = oy + (int) (e.getRawY() - y);
              if (ringMode()) layoutRing();
              else {
                clamp(bp);
                wm.updateViewLayout(badge, bp);
              }
            }
            if (e.getAction() == 1) savePos();
            return true;
          }
        });
  }

  void syncBadge() {
    if (badge != null)
      badge.setVisibility(Faces.current(pref()) == Faces.MINI ? View.GONE : icon.getVisibility());
  }

  Lantern icon;
  boolean hidden = false;
  static volatile boolean visible = false, running = false;
  WindowManager.LayoutParams lp;
  boolean registered = false;
  boolean hotWarned;
  boolean chargeWarned = false, lowWarned = false;

  void batteryWarnings() {
    if (!icon.charging) {
      chargeWarned = false;
      chargeStart = 0;
    } else if (chargeStart == 0) chargeStart = SystemClock.elapsedRealtime();
    if (icon.percent < pref().getInt("chargeTarget", 80)) chargeWarned = false;
    if (icon.percent > pref().getInt("lowTarget", 20)) lowWarned = false;
    String msg = null;
    if (icon.charging
        && icon.percent >= pref().getInt("chargeTarget", 80)
        && pref().getBoolean("chargeAlert", true)
        && !chargeWarned) {
      chargeWarned = true;
      msg =
          Ui.t(BatteryService.this, "ชาร์จถึง ", "Charged to ")
              + icon.percent
              + Ui.t(BatteryService.this, "% แล้ว", "%");
    }
    if (!icon.charging
        && icon.percent <= pref().getInt("lowTarget", 20)
        && pref().getBoolean("lowAlert", true)
        && !lowWarned) {
      lowWarned = true;
      msg = Ui.t(BatteryService.this, "แบตเตอรี่เหลือ ", "Battery left ") + icon.percent + "%";
    }
    boolean hot =
        icon.temp >= 10 * pref().getInt("heatTarget", 42) && pref().getBoolean("heat", true);
    if (hot && !hotWarned)
      msg =
          (msg == null ? "" : msg + " • ")
              + Ui.t(this, "แบตเตอรี่ร้อน ", "Battery hot ")
              + icon.temp / 10f
              + " °C";
    hotWarned = hot;
    if (msg != null) {
      NotificationManager nm = getSystemService(NotificationManager.class);
      nm.createNotificationChannel(
          new NotificationChannel(
              "batteryAlerts",
              Ui.t(BatteryService.this, "เตือนแบตเตอรี่", "Battery alerts"),
              NotificationManager.IMPORTANCE_DEFAULT));
      nm.notify(
          82,
          new Notification.Builder(this, "batteryAlerts")
              .setSmallIcon(android.R.drawable.ic_lock_idle_charging)
              .setContentTitle(Ui.t(BatteryService.this, "โคมจิ๋ว", "KomJiw"))
              .setContentText(msg)
              .build());
    }
  }

  BroadcastReceiver receiver =
      new BroadcastReceiver() {
        public void onReceive(Context c, Intent i) {
          int level = i.getIntExtra(BatteryManager.EXTRA_LEVEL, 0),
              scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
          icon.temp = i.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Integer.MIN_VALUE);
          icon.percent = scale > 0 ? Math.max(0, Math.min(100, 100 * level / scale)) : 0;
          int s = i.getIntExtra(BatteryManager.EXTRA_STATUS, 0);
          icon.charging =
              s == BatteryManager.BATTERY_STATUS_CHARGING
                  || s == BatteryManager.BATTERY_STATUS_FULL;
          icon.invalidate();
          batteryWarnings();
        }
      };

  public void onConfigurationChanged(android.content.res.Configuration cfg) {
    super.onConfigurationChanged(cfg);
    timer.postDelayed(() -> rotateLayout(), 250);
  }

  public IBinder onBind(Intent i) {
    return null;
  }

  int dp(float x) {
    return Math.round(x * getResources().getDisplayMetrics().density);
  }

  public void onCreate() {
    super.onCreate();
    running = true;
    NotificationManager nm = getSystemService(NotificationManager.class);
    nm.createNotificationChannel(
        new NotificationChannel("battery", "Battery overlay", NotificationManager.IMPORTANCE_LOW));
    PendingIntent pi =
        PendingIntent.getActivity(
            this, 0, new Intent(this, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
    startForeground(
        1,
        new Notification.Builder(this, "battery")
            .setSmallIcon(android.R.drawable.ic_lock_idle_charging)
            .setContentTitle("Lantern Battery")
            .setContentText("Lantern active")
            .setContentIntent(pi)
            .build());
    if (!Settings.canDrawOverlays(this)) {
      stopSelf();
      return;
    }
    wm = getSystemService(WindowManager.class);
    tools = new QuickTools(this);
    icon = new Lantern(this);
    int size = getSharedPreferences("lantern", 0).getInt("size", 150);
    lp =
        new WindowManager.LayoutParams(
            dp(66 * size / 100f),
            dp(88 * size / 100f),
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT);
    lp.gravity = Gravity.TOP | Gravity.RIGHT;
    lp.x = dp(getSharedPreferences("lantern", 0).getInt("offset", 3));
    lp.x = pref().getInt("mx", lp.x);
    lp.y = pref().getInt("my", 0);
    icon.setOnClickListener(
        v -> {
          try {
            tapped();
          } catch (Exception e) {
          }
        });
    try {
      wm.addView(icon, lp);
      createBadge();
      pref().registerOnSharedPreferenceChangeListener(listener);
      int[] initial = screenSize();
      screenW = initial[0];
      screenH = initial[1];
      timer.post(rotationPoll);
      registerReceiver(receiver, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
      registered = true;
      IntentFilter events = new IntentFilter(Intent.ACTION_SCREEN_ON);
      events.addAction(Intent.ACTION_SCREEN_OFF);
      registerReceiver(screen, events);
      screenRegistered = true;
      android.hardware.SensorManager sm = getSystemService(android.hardware.SensorManager.class);
      android.hardware.Sensor sensor =
          sm.getDefaultSensor(android.hardware.Sensor.TYPE_ACCELEROMETER);
      if (sensor != null)
        sm.registerListener(shake, sensor, android.hardware.SensorManager.SENSOR_DELAY_NORMAL);
      icon.setOnTouchListener(
          new View.OnTouchListener() {
            float x, y;
            int ox, oy;
            long start;

            public boolean onTouch(View v, android.view.MotionEvent e) {
              switch (e.getAction()) {
                case 0:
                  x = e.getRawX();
                  y = e.getRawY();
                  ox = lp.x;
                  oy = lp.y;
                  start = SystemClock.uptimeMillis();
                  return true;
                case 2:
                  if (!pref().getBoolean("lockPos", false)
                      && Math.abs(e.getRawX() - x) + Math.abs(e.getRawY() - y) > 12) {
                    int oldX = lp.x, oldY = lp.y;
                    lp.x = ox - (int) (e.getRawX() - x);
                    lp.y = oy + (int) (e.getRawY() - y);
                    if (ringMode()) {
                      layoutRing();
                      return true;
                    }
                    clamp(lp);
                    wm.updateViewLayout(icon, lp);
                    if (pref().getBoolean("followBadge", true)) {
                      bp.x += lp.x - oldX;
                      bp.y += lp.y - oldY;
                      clamp(bp);
                      wm.updateViewLayout(badge, bp);
                    }
                  }
                  return true;
                case 1:
                  savePos();
                  if (Math.abs(e.getRawX() - x) + Math.abs(e.getRawY() - y) < 12) {
                    if (SystemClock.uptimeMillis() - start > 600)
                      startActivity(
                          new Intent(BatteryService.this, MainActivity.class)
                              .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                    else v.performClick();
                  }
                  return true;
              }
              return true;
            }
          });
      hidden = getSharedPreferences("lantern", 0).getBoolean("unusedEventOnly", false);
      icon.setVisibility(hidden ? View.GONE : View.VISIBLE);
      syncBadge();
      notifyState();
    } catch (Exception e) {
      stopSelf();
    }
  }

  boolean screenRegistered = false;
  long lastShake = 0;
  BroadcastReceiver screen =
      new BroadcastReceiver() {
        public void onReceive(Context c, Intent i) {
          if (Intent.ACTION_SCREEN_OFF.equals(i.getAction())) {
            timer.removeCallbacks(singleTap);
            lastTap = 0;
            if (tools != null && tools.wheel != null) tools.close();
            rest = SystemClock.elapsedRealtime();
            return;
          }
          if (!hidden
              && !pref().getBoolean("focus", false)
              && icon != null
              && getSharedPreferences("lantern", 0).getBoolean("greet", true)) {
            icon.alert = true;
            icon.setVisibility(View.VISIBLE);
            syncBadge();
            icon.invalidate();
            timer.removeCallbacks(finishNotice);
            timer.postDelayed(finishNotice, 5000);
          }
        }
      };
  android.hardware.SensorEventListener shake =
      new android.hardware.SensorEventListener() {
        public void onAccuracyChanged(android.hardware.Sensor s, int a) {}

        public void onSensorChanged(android.hardware.SensorEvent e) {
          float[] v = e.values;
          long now = SystemClock.uptimeMillis();
          if (!pref().getBoolean("focus", false)
              && icon != null
              && now - lastShake > 2000
              && getSharedPreferences("lantern", 0).getBoolean("shake", true)
              && v[0] * v[0] + v[1] * v[1] + v[2] * v[2] > 400) {
            lastShake = now;
            icon.pose = (int) (Math.random() * 5);
            icon.invalidate();
            timer.postDelayed(
                () -> {
                  if (icon != null) {
                    icon.pose = -1;
                    icon.invalidate();
                  }
                },
                5000);
          }
        }
      };
  Handler timer = new Handler(Looper.getMainLooper());
  Runnable finishNotice =
      () -> {
        if (icon != null) {
          icon.alert = false;
          icon.invalidate();
          icon.setVisibility(hidden ? View.GONE : View.VISIBLE);
          syncBadge();
        }
      };
  Runnable returnOverlay =
      () -> {
        hideUntil = 0;
        if (icon != null) {
          hidden = false;
          icon.setVisibility(View.VISIBLE);
          syncBadge();
          notifyState();
        }
      };

  public int onStartCommand(Intent i, int flags, int id) {
    if (tools != null && tools.wheel != null) tools.close();
    if (i != null && "hideTimed".equals(i.getAction()) && icon != null) {
      hidden = true;
      icon.setVisibility(View.GONE);
      syncBadge();
      notifyState();
      timer.removeCallbacks(returnOverlay);
      hideUntil = SystemClock.elapsedRealtime() + 60000L * i.getIntExtra("minutes", 15);
      return START_STICKY;
    }
    if (i != null && "notice".equals(i.getAction()) && icon != null) {
      icon.alert = true;
      icon.setVisibility(View.VISIBLE);
      syncBadge();
      icon.invalidate();
      timer.removeCallbacks(finishNotice);
      timer.postDelayed(finishNotice, 5000);
      return START_STICKY;
    }
    if (i != null && "toggle".equals(i.getAction()) && icon != null) {
      hideUntil = 0;
      hidden = !hidden;
      icon.setVisibility(hidden ? View.GONE : View.VISIBLE);
      syncBadge();
      notifyState();
    } else if (icon != null) {
      hidden = getSharedPreferences("lantern", 0).getBoolean("unusedEventOnly", false);
      icon.setVisibility(hidden ? View.GONE : View.VISIBLE);
      syncBadge();
      int size = getSharedPreferences("lantern", 0).getInt("size", 150);
      lp.width = dp(66 * size / 100f);
      lp.height = dp(88 * size / 100f);
      if (!pref().contains("mx")) {
        lp.x = dp(pref().getInt("offset", 3));
        lp.y = 0;
        bp.x = lp.x + lp.width / 2 - bp.width / 2;
        bp.y = lp.height;
      }
      badgeLayout();
      clamp(lp);
      if (icon.getParent() != null) wm.updateViewLayout(icon, lp);
      notifyState();
    }
    return START_STICKY;
  }

  void notifyState() {
    visible = !hidden;
    android.service.quicksettings.TileService.requestListeningState(
        this, new ComponentName(this, LanternTile.class));
    PendingIntent toggle =
        PendingIntent.getService(
            this,
            2,
            new Intent(this, BatteryService.class).setAction("toggle"),
            PendingIntent.FLAG_IMMUTABLE);
    PendingIntent open =
        PendingIntent.getActivity(
            this, 0, new Intent(this, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
    getSystemService(NotificationManager.class)
        .notify(
            1,
            new Notification.Builder(this, "battery")
                .setSmallIcon(android.R.drawable.ic_lock_idle_charging)
                .setContentTitle("Lantern Battery")
                .setContentText(
                    hidden
                        ? Ui.t(BatteryService.this, "แตะเพื่อแสดงโคมไฟ", "Tap to show")
                        : Ui.t(BatteryService.this, "แตะเพื่อซ่อนโคมไฟ", "Tap to hide"))
                .setContentIntent(toggle)
                .setOngoing(true)
                .addAction(
                    new Notification.Action.Builder(
                            null,
                            hidden
                                ? Ui.t(BatteryService.this, "แสดง", "Show")
                                : Ui.t(BatteryService.this, "ซ่อน", "Hide"),
                            toggle)
                        .build())
                .addAction(
                    new Notification.Action.Builder(
                            null, Ui.t(BatteryService.this, "ตั้งค่า", "Settings"), open)
                        .build())
                .build());
  }

  public void onDestroy() {
    chargeStart = 0;
    pref().unregisterOnSharedPreferenceChangeListener(listener);
    dismiss();
    if (tools != null && tools.lit != null) tools.torch();
    if (tools != null) {
      tools.close();
      tools = null;
    }
    timer.removeCallbacksAndMessages(null);
    if (screenRegistered) unregisterReceiver(screen);
    getSystemService(android.hardware.SensorManager.class).unregisterListener(shake);
    running = false;
    visible = false;
    android.service.quicksettings.TileService.requestListeningState(
        this, new ComponentName(this, LanternTile.class));
    if (registered) unregisterReceiver(receiver);
    if (badge != null && badge.isAttachedToWindow()) wm.removeView(badge);
    if (icon != null && icon.isAttachedToWindow()) wm.removeView(icon);
    super.onDestroy();
  }

  static class Lantern extends View {
    int temp = 0;
    int pose = -1;
    int percent = 0;
    boolean charging = false;
    Paint p = new Paint(3);
    Bitmap[] images = Mascot.load();
    final RectF[] frames = new RectF[5];
    boolean alert = false;

    Lantern(Context c) {
      super(c);
      for (int i = 0; i < 5; i++) {
        Bitmap b =
            BitmapFactory.decodeFile(new java.io.File(c.getFilesDir(), i + ".png").getPath());
        if (b != null) images[i] = b;
        if (images[i] != null) frames[i] = Faces.mascot(images[i]);
      }
    }

    void color(int c) {
      p.setShader(null);
      p.setStyle(Paint.Style.FILL);
      p.setColor(c);
    }

    void line(Canvas c, float x, float y, float xx, float yy, int col, float w) {
      color(col);
      p.setStrokeWidth(w);
      p.setStrokeCap(Paint.Cap.ROUND);
      c.drawLine(x, y, xx, yy, p);
    }

    protected void onDraw(Canvas c) {
      super.onDraw(c);
      c.save();

      SharedPreferences config = getContext().getSharedPreferences("lantern", 0);
      int mode = Faces.current(config);
      boolean ring = mode != Faces.CLASSIC;
      c.scale(getWidth() / 66f, getHeight() / (ring ? 66f : 88f));
      if (ring) Faces.ring(c, config, mode, percent, charging);
      if (config.getBoolean("swing", false)) {
        c.translate(0, (float) Math.sin(SystemClock.uptimeMillis() / 850.0) * (ring ? 1 : 2));
        if (isShown()) postInvalidateDelayed(100);
      }
      int hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY);
      boolean night =
          getContext().getSharedPreferences("lantern", 0).getBoolean("night", true)
              && (hour >= 22 || hour < 6);
      int index =
          alert
              ? 4
              : pose >= 0
                  ? pose
                  : charging
                      ? 4
                      : night ? 3 : percent >= 80 ? 0 : percent >= 50 ? 1 : percent >= 20 ? 2 : 3;
      Bitmap b = images[index];
      if (charging) {
        c.save();
        if (ring) {
          c.translate(33, 31);
          c.scale(.76f, .76f);
          c.translate(-33, -44);
        }
        int strength = getContext().getSharedPreferences("lantern", 0).getInt("glow", 80);
        int alpha =
            (int) (strength * 2.55 * (.8 + .2 * Math.sin(SystemClock.uptimeMillis() / 500.0)));
        color(Color.WHITE);
        p.setShader(
            new RadialGradient(
                33,
                44,
                33,
                new int[] {
                  Color.argb(alpha, 255, 160, 0), Color.argb(alpha, 255, 110, 0), 0x00ff7800
                },
                new float[] {0f, .65f, 1f},
                Shader.TileMode.CLAMP));
        c.drawCircle(33, 44, 33, p);
        p.setShader(null);
        c.restore();
        if (isShown()) postInvalidateDelayed(100);
      }
      if (b != null) {
        float w = charging ? 48 : 62, h = charging ? 64 : 78;
        if (!ring && night && !charging && !alert && pose < 0) {
          float z = getContext().getSharedPreferences("lantern", 0).getInt("sleepSize", 65) / 100f;
          w *= z;
          h *= z;
        }
        float scale = Math.min(w / b.getWidth(), h / b.getHeight());
        w = b.getWidth() * scale;
        h = b.getHeight() * scale;
        color(Color.WHITE);
        p.setFilterBitmap(true);
        float light = (charging || alert) ? 1f : .38f + .62f * percent / 100f;
        p.setColorFilter(
            new LightingColorFilter(
                Color.rgb((int) (255 * light), (int) (255 * light), (int) (255 * light)), 0));
        p.setAlpha(
            getContext().getSharedPreferences("lantern", 0).getInt("opacity", 100) * 255 / 100);
        c.drawBitmap(
            b, null, ring ? frames[index] : new RectF(33 - w / 2, 9, 33 + w / 2, 9 + h), p);
        p.setColorFilter(null);
      }
      if (isShown()) postInvalidateDelayed(1000);
      c.restore();
    }
  }
}

package com.jaroen.batteryicon;

import android.content.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.view.*;
import android.widget.*;
import java.util.Locale;

final class Faces {
  static final int CLASSIC = 0, RING = 1, MINI = 2, FULL = 3;

  static int current(SharedPreferences s) {
    return Math.max(0, Math.min(3, s.getInt("face", 0)));
  }

  static String time(SharedPreferences s) {
    return java.time.LocalTime.now()
        .format(
            java.time.format.DateTimeFormatter.ofPattern(
                (s.getBoolean("twelve", false) ? "hh" : "HH")
                    + ":mm"
                    + (s.getBoolean("seconds", false) ? ":ss" : "")
                    + (s.getBoolean("twelve", false) ? " a" : ""),
                Locale.US));
  }

  static void ring(Canvas c, SharedPreferences s, int mode, int level, int temp, boolean charging) {
    Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    int width = Math.max(1, Math.min(6, s.getInt("stroke", 3)));
    int alpha = Math.max(0, Math.min(255, s.getInt("ringAlpha", 100) * 255 / 100));
    int color =
        level >= 80 ? 0xff39bc82 : level >= 50 ? 0xffffc549 : level >= 20 ? 0xffff8b39 : 0xffed464d;
    if (s.getBoolean("gold", false)) color = 0xffefbd5d;
    p.setStyle(Paint.Style.STROKE);
    p.setStrokeWidth(width);
    p.setStrokeCap(Paint.Cap.ROUND);
    p.setColor(0xff502533);
    p.setAlpha(alpha / 3);
    c.drawCircle(33, 34, 29, p);
    p.setColor(color);
    p.setAlpha(alpha);
    c.drawArc(4, 5, 62, 63, -90, level * 3.6f, false, p);
    if (charging && s.getBoolean("pulseRing", true)) {
      p.setColor(0xffffdf91);
      p.setAlpha(alpha);
      c.drawArc(4, 5, 62, 63, android.os.SystemClock.uptimeMillis() % 3000 * .12f, 34, false, p);
    }
    if (mode == MINI) return;
    String text = level + "%";
    if (mode == FULL)
      text +=
          " · "
              + (temp == Integer.MIN_VALUE ? "—" : String.format(Locale.US, "%.1f°C", temp / 10f));
    p.setStyle(Paint.Style.FILL);
    p.setColor(0xff721b2e);
    int inset = mode == FULL ? 1 : 14;
    c.drawRoundRect(inset, 65, 66 - inset, 80, 7, 7, p);
    p.setColor(0xffffe8ae);
    p.setTextAlign(Paint.Align.CENTER);
    p.setTypeface(Typeface.DEFAULT_BOLD);
    p.setTextSize(10);
    if (p.measureText(text) > 60) p.setTextSize(600 / p.measureText(text));
    c.drawText(text, 33, 72.5f - (p.ascent() + p.descent()) / 2, p);
  }

  static void picker(MainActivity a) {
    SharedPreferences s = a.prefs;
    String[] names = {
      a.tr("ดั้งเดิม", "Classic"),
      a.tr("วงแหวน", "Ring"),
      a.tr("มินิมอล", "Minimal"),
      a.tr("ครบถ้วน", "Full")
    };
    String[] hints = {
      a.tr("ป้ายแบตสลับเวลา", "Battery / clock"),
      a.tr("วงแบตและป้ายเวลา", "Ring and clock"),
      a.tr("วงแบต ไม่มีป้าย", "Ring only"),
      a.tr("แบต เวลา อุณหภูมิ", "Battery, time, °C")
    };
    a.info(a.tr("หน้าตาโคมจิ๋ว  ·  แตะเพื่อเลือก", "Lantern style  ·  Tap to apply"));
    int cols = a.getResources().getConfiguration().screenWidthDp >= 600 ? 4 : 2;
    LinearLayout[] cards = new LinearLayout[4];
    TextView[] labels = new TextView[4];
    Bitmap sample = Mascot.load()[0];
    Runnable update =
        () -> {
          for (int i = 0; i < 4; i++) {
            boolean selected = current(s) == i;
            GradientDrawable bg = new GradientDrawable();
            bg.setCornerRadius(a.dp(17));
            bg.setColor(
                Ui.dark(a)
                    ? (selected ? 0xff592337 : 0xff33242b)
                    : (selected ? 0xffffe9bc : 0xfffffcf5));
            bg.setStroke(
                a.dp(selected ? 2 : 1),
                selected ? (Ui.dark(a) ? 0xffffcd70 : 0xff8a2035) : 0x55997245);
            cards[i].setBackground(bg);
            cards[i].setSelected(selected);
            labels[i].setText((selected ? "✓  " : "") + names[i]);
            cards[i].getChildAt(0).invalidate();
          }
        };
    a.updateFaces = update;
    LinearLayout row = null;
    for (int i = 0; i < 4; i++) {
      final int mode = i;
      if (i % cols == 0) {
        row = new LinearLayout(a);
        a.home.addView(row);
      }
      LinearLayout card = cards[i] = new LinearLayout(a);
      card.setOrientation(1);
      card.setGravity(Gravity.CENTER);
      card.setPadding(4, a.dp(10), 4, a.dp(10));
      LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -1, 1);
      lp.setMargins(a.dp(3), a.dp(4), a.dp(3), a.dp(4));
      row.addView(card, lp);
      card.addView(
          new View(a) {
            protected void onDraw(Canvas c) {
              float z = Math.min(getWidth() / 72f, getHeight() / 104f);
              c.translate((getWidth() - 66 * z) / 2, 0);
              c.scale(z, z);
              Paint p = new Paint(3);
              if (mode != CLASSIC) ring(c, s, mode, 85, 324, false);
              c.drawBitmap(
                  sample,
                  null,
                  mode == CLASSIC ? new RectF(3, 9, 63, 69) : new RectF(12, 13, 54, 55),
                  p);
              if (mode != MINI) {
                p.setColor(0xff801e2e);
                c.drawRoundRect(11, 83, 55, 101, 9, 9, p);
                p.setTextAlign(Paint.Align.CENTER);
                p.setTextSize(12);
                p.setColor(0xffffdfa3);
                String stamp = mode == CLASSIC ? "85%" : time(s);
                if (p.measureText(stamp) > 40) p.setTextSize(480 / p.measureText(stamp));
                c.drawText(stamp, 33, 92 - (p.ascent() + p.descent()) / 2, p);
              }
            }
          },
          new LinearLayout.LayoutParams(-1, a.dp(108)));
      labels[i] = new TextView(a);
      labels[i].setTextSize(17);
      card.addView(labels[i]);
      TextView hint = new TextView(a);
      hint.setGravity(Gravity.CENTER);
      hint.setText(hints[i]);
      hint.setTextSize(13);
      card.addView(hint);
      card.setContentDescription(names[i] + " " + hints[i]);
      card.setFocusable(true);
      card.setOnClickListener(
          v -> {
            s.edit().putInt("face", mode).apply();
            update.run();
            card.announceForAccessibility(names[mode]);
          });
    }
    update.run();
  }
}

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

  static String badgeText(SharedPreferences s, int mode, int temp) {
    String clock = time(s);
    return mode == FULL && temp != Integer.MIN_VALUE
        ? clock + String.format(Locale.US, "  ·  %.1f°C", temp / 10f)
        : clock;
  }

  static void ring(Canvas c, SharedPreferences s, int mode, int level, boolean charging) {
    Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    float width = Math.max(1, Math.min(6, s.getInt("stroke", 3))) * .8f;
    int alpha = Math.max(0, Math.min(255, s.getInt("ringAlpha", 100) * 255 / 100));
    int color =
        level >= 80 ? 0xff39bc82 : level >= 50 ? 0xffffc549 : level >= 20 ? 0xffff8b39 : 0xffed464d;
    if (s.getBoolean("gold", false)) color = 0xffefbd5d;
    boolean mini = mode == MINI;
    float start = mini ? -90 : RingLayout.START, sweep = mini ? 360 : RingLayout.SWEEP;
    p.setStyle(Paint.Style.STROKE);
    p.setStrokeWidth(width);
    p.setStrokeCap(Paint.Cap.ROUND);
    p.setColor(0xff502533);
    p.setAlpha(alpha / 3);
    c.drawArc(4, 3, 62, 61, start, sweep, false, p);
    p.setColor(color);
    p.setAlpha(alpha);
    if (level > 0)
      c.drawArc(4, 3, 62, 61, start, mini ? level * 3.6f : RingLayout.progress(level), false, p);
    if (charging && s.getBoolean("pulseRing", true)) {
      p.setColor(0xffffcd65);
      p.setAlpha(alpha);
      float phase = (android.os.SystemClock.uptimeMillis() % 2800) / 2800f;
      float head = phase * (sweep + 32);
      float tail = Math.max(0, head - 32);
      c.drawArc(4, 3, 62, 61, start + tail, Math.min(sweep, head) - tail, false, p);
    }
    if (mini) return;
    String text = level + "%";
    p.setTextAlign(Paint.Align.CENTER);
    p.setTypeface(Typeface.DEFAULT_BOLD);
    p.setTextSize(8.5f);
    if (p.measureText(text) > 21) p.setTextSize(8.5f * 21 / p.measureText(text));
    float baseline = 59.5f - (p.ascent() + p.descent()) / 2;
    p.setStrokeJoin(Paint.Join.ROUND);
    p.setStrokeWidth(1.55f);
    p.setColor(0xfffff3d7);
    c.drawText(text, 33, baseline, p);
    p.setStyle(Paint.Style.FILL);
    p.setColor(0xff691a2d);
    c.drawText(text, 33, baseline, p);
  }

  // Measure once, ignoring transparent padding in built-in or imported poses.
  static RectF mascot(Bitmap source) {
    float sample = Math.min(1f, 96f / Math.max(source.getWidth(), source.getHeight()));
    Bitmap b =
        Bitmap.createScaledBitmap(
            source,
            Math.max(1, Math.round(source.getWidth() * sample)),
            Math.max(1, Math.round(source.getHeight() * sample)),
            true);
    int w = b.getWidth(), h = b.getHeight();
    int[] pixels = new int[w * h];
    b.getPixels(pixels, 0, w, 0, 0, w, h);
    int left = w, top = h, right = 0, bottom = 0;
    for (int i = 0; i < pixels.length; i++)
      if ((pixels[i] >>> 24) > 24) {
        int x = i % w, y = i / w;
        left = Math.min(left, x);
        top = Math.min(top, y);
        right = Math.max(right, x + 1);
        bottom = Math.max(bottom, y + 1);
      }
    if (right <= left) return new RectF();
    float cx = (left + right) * .5f, cy = (top + bottom) * .5f;
    float scale = 45f / Math.max(right - left, bottom - top);
    for (int i = 0; i < pixels.length; i++)
      if ((pixels[i] >>> 24) > 24) {
        float dx = i % w + .5f - cx, dy = i / w + .5f - cy;
        double radius = Math.hypot(dx, dy);
        if (radius * scale > 25) scale = (float) (25 / radius);
      }
    return new RectF(
        33 - cx * scale, 31 - cy * scale, 33 + (w - cx) * scale, 31 + (h - cy) * scale);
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
    Bitmap sample = Mascot.get(a, 0);
    RectF preview = mascot(sample);
    RectF classic = new RectF();
    classic.set(0, 0, sample.getWidth(), sample.getHeight());
    Matrix fit = new Matrix();
    fit.setRectToRect(
        new RectF(0, 0, sample.getWidth(), sample.getHeight()),
        new RectF(3, 9, 63, 69),
        Matrix.ScaleToFit.CENTER);
    fit.mapRect(classic);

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
              if (mode != CLASSIC) ring(c, s, mode, 85, false);
              c.drawBitmap(sample, null, mode == CLASSIC ? classic : preview, p);
              if (mode != MINI) {
                p.setColor(0xff801e2e);
                float cy = mode == CLASSIC ? 90 : 77;
                String stamp = mode == CLASSIC ? "85%" : badgeText(s, mode, 324);
                p.setTextAlign(Paint.Align.CENTER);
                p.setTypeface(Typeface.DEFAULT_BOLD);
                p.setTextSize(9);
                float half = Math.max(18, Math.min(32, p.measureText(stamp) / 2 + 5));
                if (p.measureText(stamp) > half * 2 - 7)
                  p.setTextSize(9 * (half * 2 - 7) / p.measureText(stamp));
                c.drawRoundRect(33 - half, cy - 8, 33 + half, cy + 8, 8, 8, p);
                p.setColor(0xffffdfa3);
                c.drawText(stamp, 33, cy - (p.ascent() + p.descent()) / 2, p);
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

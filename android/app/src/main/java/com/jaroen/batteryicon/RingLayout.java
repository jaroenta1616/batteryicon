package com.jaroen.batteryicon;

/**
 * Window coordinates use TOP | RIGHT. Keep attached clocks below the ring, and let a detached clock
 * retain its position unless it collides.
 */
final class RingLayout {
  static final float START = 120, SWEEP = 300;

  static float progress(int percent) {
    return SWEEP * Math.max(0, Math.min(100, percent)) / 100f;
  }

  static float scale(boolean night, boolean charging, int sleepSize) {
    return night && !charging ? Math.max(30, Math.min(100, sleepSize)) / 100f : 1f;
  }

  static int clamp(int value, int max) {
    return Math.max(0, Math.min(value, max));
  }

  int x, y, side, clockX, clockY, clockW, clockH;

  void arrange(
      int width,
      int height,
      int diameter,
      int left,
      int top,
      int badgeWidth,
      int badgeHeight,
      int bx,
      int by,
      int gap,
      boolean attached) {
    clockW = Math.min(width, badgeWidth);
    clockH = Math.min(height / 3, badgeHeight);
    side = Math.min(diameter, Math.min(width, height - clockH - gap));
    int inset = attached ? Math.max(0, (clockW - side) / 2) : 0;
    x = Math.max(inset, clamp(left, width - side - inset));
    y = clamp(top, height - side - clockH - gap);
    clockX = clamp(bx, width - clockW);
    clockY = clamp(by, height - clockH);
    boolean overlap =
        clockX < x + side + gap
            && clockX + clockW + gap > x
            && clockY < y + side + gap
            && clockY + clockH + gap > y;
    if (attached || overlap) {
      clockX = clamp(x + (side - clockW) / 2, width - clockW);
      clockY = y + side + gap;
    }
  }
}

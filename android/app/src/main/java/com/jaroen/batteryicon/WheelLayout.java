package com.jaroen.batteryicon;

/** Coordinates are tile centres in the available overlay rectangle, last is the lantern. */
final class WheelLayout {
  static int[][] place(int width, int height, int x, int y, int count, int size) {
    if (count < 1 || count > 8 || size <= 0) return null;
    int half = (size + 1) / 2 + 2;
    double radius = size * (count >= 7 ? 1.56 : 1.28);
    int pad = (int) Math.ceil(radius) + half;
    int[][] points = new int[count + 1][2];
    // Keep the wheel anchored to a lantern near an edge when an inward fan fits.
    if (x < pad || x > width - pad || y < pad || y > height - pad) {
      double direction = Math.atan2(height / 2. - y, width / 2. - x);
      for (int r = 13; r <= 46; r += 2) {
        double distance = size * r / 10.;
        double step = 2 * Math.asin(.735 * size / distance);
        if (step * (count - 1) > Math.PI * 1.25) continue;
        for (int shift = 0; shift <= 12; shift++) {
          double start =
              direction
                  - step * (count - 1) / 2
                  + ((shift + 1) / 2) * (shift % 2 == 0 ? 1 : -1) * Math.PI / 24;
          if (fit(
              points,
              width,
              height,
              Math.max(half, Math.min(width - half, x)),
              Math.max(half, Math.min(height - half, y)),
              distance,
              start,
              step,
              half)) return points;
        }
      }
    }
    if (width < 2 * pad || height < 2 * pad) return null;
    return fit(
            points,
            width,
            height,
            Math.max(pad, Math.min(width - pad, x)),
            Math.max(pad, Math.min(height - pad, y)),
            radius,
            -Math.PI / 2,
            Math.PI * 2 / count,
            half)
        ? points
        : null;
  }

  private static boolean fit(
      int[][] p, int w, int h, int x, int y, double r, double start, double step, int half) {
    for (int i = 0; i < p.length; i++) {
      p[i][0] = i == p.length - 1 ? x : x + (int) Math.round(Math.cos(start + i * step) * r);
      p[i][1] = i == p.length - 1 ? y : y + (int) Math.round(Math.sin(start + i * step) * r);
      if (p[i][0] < half || p[i][0] > w - half || p[i][1] < half || p[i][1] > h - half)
        return false;
      for (int j = 0; j < i; j++)
        if (Math.max(Math.abs(p[i][0] - p[j][0]), Math.abs(p[i][1] - p[j][1])) < 2 * half - 4)
          return false;
    }
    return true;
  }
}

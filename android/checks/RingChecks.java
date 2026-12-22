package com.jaroen.batteryicon;

public final class RingChecks {
  public static void main(String[] args) {
    assert RingLayout.progress(22) == 66f;
    assert RingLayout.progress(100) == 300f;
    assert RingLayout.progress(0) == 0f;
    assert RingLayout.scale(true, false, 65) == .65f;
    assert RingLayout.scale(false, false, 65) == 1f;
    assert RingLayout.scale(true, true, 65) == 1f;
    RingLayout r = new RingLayout();
    // The 1.00 layout could leave the old time inside a resized ring.
    r.arrange(330, 445, 200, 110, 20, 84, 36, 168, 170, 4, false);
    assert r.clockY == 224 && r.clockX == 168;
    r.arrange(330, 445, 200, 110, 20, 84, 36, 10, 340, 4, false);
    assert r.clockY == 340 && r.clockX == 10;
    int cases = 0;
    for (int w : new int[] {280, 360, 800, 1280})
      for (int h : new int[] {200, 320, 540, 1024})
        for (int d : new int[] {24, 33, 64, 99, 158})
          for (int bh : new int[] {12, 17, 42})
            for (float factor : new float[] {2.45f, 3.85f, 5.1f, 6.5f})
              for (int x : new int[] {0, w / 2, w})
                for (int y : new int[] {0, h / 2, h})
                  for (boolean follow : new boolean[] {false, true}) {
                    r.arrange(w, h, d, x, y, Math.round(bh * factor), bh, w / 2, h / 2, 2, follow);
                    assert r.x >= 0 && r.y >= 0 && r.x + r.side <= w && r.y + r.side <= h;
                    assert r.clockX >= 0
                        && r.clockY >= 0
                        && r.clockX + r.clockW <= w
                        && r.clockY + r.clockH <= h;
                    assert r.clockY >= r.y + r.side + 2
                        || r.clockY + r.clockH + 2 <= r.y
                        || r.clockX >= r.x + r.side + 2
                        || r.clockX + r.clockW + 2 <= r.x;
                    if (follow) {
                      assert r.clockY == r.y + r.side + 2;
                      assert Math.abs(2 * r.x + r.side - 2 * r.clockX - r.clockW) <= 1;
                    }
                    cases++;
                  }
    System.out.println(cases + " geometry checks passed");
  }
}

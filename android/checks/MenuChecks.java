package com.jaroen.batteryicon;

import com.jaroen.batteryicon.MenuTree.Entry;
import java.util.*;

public class MenuChecks {
  public static void main(String[] args) throws Exception {
    MenuTree menu = new MenuTree();
    for (int i = 0; i < 8; i++) {
      Entry e = new Entry();
      e.name = "หมวด " + i;
      assert menu.save(e);
    }
    Entry ninth = new Entry();
    assert !menu.save(ninth);
    Entry root = menu.items.get(0), other = menu.items.get(1);
    ninth.parent = root.id;
    assert menu.save(ninth);
    assert !menu.move(root, ninth.id);
    assert !menu.move(ninth, ninth.id);
    assert !menu.move(ninth, "");
    assert menu.move(ninth, other.id);
    Entry link = new Entry();
    link.parent = ninth.id;
    link.kind = "web";
    link.target = "https://example.org/ศาลเจ้า?test=1";
    link.star = true;
    link.tab = true;
    link.icon = "🏮";
    assert menu.save(link);
    assert !menu.move(other, link.id);
    assert !menu.move(other, ninth.id);
    for (int i = 0; i < 25; i++) {
      Entry e = new Entry();
      e.parent = ninth.id;
      assert menu.save(e);
    }
    assert menu.children(ninth.id).size() == 26;
    menu.reorder(other, root);
    assert menu.children("").get(0) == other;
    MenuTree loaded = MenuTree.parse(menu.encode());
    Entry restored = loaded.get(link.id);
    assert restored.target.equals(link.target)
        && restored.tab
        && restored.icon.equals(link.icon)
        && restored.star;
    assert loaded.under(restored.parent, other.id) && loaded.children("").size() == 8;
    loaded.delete(loaded.get(other.id));
    assert loaded.get(link.id) == null && loaded.items.size() == 7;
    Entry hidden = new Entry();
    hidden.hidden = true;
    assert menu.save(hidden);
    assert menu.children("").size() == 9;
    Entry wrong = new Entry(hidden.json());
    wrong.hidden = false;
    assert !menu.save(wrong);
    assert menu.move(root, ninth.id);
    assert menu.save(wrong);
    assert MenuTree.web("https://example.org");
    assert !MenuTree.web("javascript:alert(1)");
    assert !MenuTree.web("file:///system");
    assert !MenuTree.web("https://");
    for (String bad :
        new String[] {
          "[{\"id\":\"a\",\"kind\":\"folder\",\"parent\":\"a\"}]",
          "[{\"id\":\"a\",\"kind\":\"folder\",\"parent\":\"missing\"}]"
        }) {
      try {
        MenuTree.parse(bad);
        throw new AssertionError();
      } catch (IllegalArgumentException ok) {
      }
    }
    int cases = 0;
    for (int w : new int[] {320, 360, 411, 600, 800, 1200})
      for (int h : new int[] {300, 540, 700, 1000})
        for (int x : new int[] {0, 30, w / 2, w - 30, w})
          for (int y : new int[] {0, 40, h / 2, h - 40, h})
            for (int n = 1; n <= 8; n++) {
              int size = 76;
              int[][] p = null;
              for (; size >= 64; size -= 4) {
                p = WheelLayout.place(w, h, x, y, n, size);
                if (p != null) break;
              }
              assert p != null && p.length == n + 1 : "missing " + w + " " + h + " " + n;
              for (int i = 0; i <= n; i++) {
                assert p[i][0] >= size / 2
                    && p[i][1] >= size / 2
                    && p[i][0] + size / 2 <= w
                    && p[i][1] + size / 2 <= h;
                for (int j = 0; j < i; j++)
                  assert Math.max(Math.abs(p[i][0] - p[j][0]), Math.abs(p[i][1] - p[j][1])) >= size;
              }
              cases++;
            }
    assert WheelLayout.place(120, 140, 60, 70, 8, 64) == null;
    System.out.println(
        "Menu operations and JSON round trip passed. Tested " + cases + " wheel layouts.");
  }
}

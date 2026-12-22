package com.jaroen.batteryicon;

import android.content.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.util.Base64;
import android.view.*;
import android.widget.*;
import com.jaroen.batteryicon.MenuTree.Entry;
import java.util.*;

final class MenuBook {
  final Context c;
  final SharedPreferences data, prefs;
  final MenuTree tree;
  static final int[] colors = {
    0xff7e2034, 0xff97521b, 0xff235955, 0xff314e7a, 0xff65427b, 0xff383740
  };
  static final String[] symbols = {
    "📝", "🧮", "⏰", "⌛", "◐", "✓", "🌙", "⏱", "📅", "☀", "⭐", "🔦", "🎙", "⋯", "⚙", "📁", "⛩️",
    "🏮", "🌐", "📱", "📌", "❤️", "🧧", "📋", "🏠", "🙏"
  };
  static final String[] tools = Arrays.copyOf(QuickTools.ids, QuickTools.ids.length + 2);

  static {
    tools[tools.length - 2] = "All";
    tools[tools.length - 1] = "Settings";
  }

  MenuBook(Context context) {
    c = context;
    data = c.getSharedPreferences("tools", 0);
    prefs = c.getSharedPreferences("lantern", 0);
    if (data.contains(MenuTree.KEY)) {
      try {
        tree = MenuTree.parse(data.getString(MenuTree.KEY, "[]"));
      } catch (Exception ex) {
        throw new IllegalStateException(ex);
      }
    } else {
      tree = new MenuTree();
      for (String key : (prefs.getString("order", QuickTools.defaults) + ",All").split(",")) {
        if (!Arrays.asList(tools).contains(key)) continue;
        Entry e = new Entry();
        e.kind = "tool";
        e.target = key;
        tree.save(e);
      }
    }
  }

  void persist() {
    data.edit().putString(MenuTree.KEY, tree.encode()).apply();
  }

  String tr(String th, String en) {
    return Ui.t(c, th, en);
  }

  int dp(float x) {
    return Math.round(x * c.getResources().getDisplayMetrics().density);
  }

  String toolName(String key) {
    int i = Arrays.asList(tools).indexOf(key);
    if (i < 0) return key;
    if (key.equals("All")) return tr("ทั้งหมด", "All tools");
    if (key.equals("Settings")) return tr("ตั้งค่า", "Settings");
    return tr(
        QuickTools.names[i],
        new String[] {
              "Notes",
              "Calculator",
              "Reminders",
              "Timer",
              "Opacity",
              "Tasks",
              "Hide",
              "Stopwatch",
              "Calendar",
              "Brightness",
              "Favorite",
              "Torch",
              "Voice"
            }
            [i]);
  }

  String title(Entry e) {
    return e.name.isEmpty() ? toolName(e.target) : e.name;
  }

  String glyph(Entry e) {
    if (!e.icon.isEmpty()) return e.icon;
    switch (e.kind) {
      case "tool":
        return symbols[Math.max(0, Arrays.asList(tools).indexOf(e.target))];
      case "web":
        return "🌐";
      case "note":
        return "📝";
      case "app":
        return "📱";
      default:
        return "📁";
    }
  }

  boolean enabled(Entry e) {
    return !e.hidden
        && (!e.kind.equals("tool") || prefs.getBoolean("menu" + e.target, true))
        && (!e.kind.equals("note") || prefs.getBoolean("menuNotes", true));
  }

  List<Entry> visible(String parent) {
    List<Entry> result = tree.children(parent);
    result.removeIf(x -> !enabled(x));
    return result;
  }

  Entry favorite() {
    for (Entry e : tree.items)
      if (e.star) {
        Entry cursor = e;
        while (cursor != null && enabled(cursor)) {
          if (cursor.parent.isEmpty()) return e;
          cursor = tree.get(cursor.parent);
        }
      }
    return null;
  }

  GradientDrawable bg(int color, int radius) {
    GradientDrawable bg = new GradientDrawable();
    bg.setColor(color);
    bg.setCornerRadius(dp(radius));
    return bg;
  }

  View icon(Entry e, int size) {
    if (!e.image.isEmpty())
      try {
        byte[] b = Base64.decode(e.image, Base64.DEFAULT);
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        BitmapFactory.decodeByteArray(b, 0, b.length, o);
        if (o.outWidth > 0 && o.outWidth <= 128 && o.outHeight > 0 && o.outHeight <= 128) {
          ImageView v = new ImageView(c);
          v.setImageBitmap(BitmapFactory.decodeByteArray(b, 0, b.length));
          return v;
        }
      } catch (Exception ignored) {
      }
    TextView t = new TextView(c);
    t.setGravity(Gravity.CENTER);
    t.setIncludeFontPadding(false);
    t.setTextSize(size);
    t.setTextColor(0xffffe3a2);
    t.setText(glyph(e));
    return t;
  }

  View tile(Entry e, boolean round, Runnable run) {
    LinearLayout tile = new LinearLayout(c);
    tile.setGravity(Gravity.CENTER);
    tile.setOrientation(1);
    GradientDrawable shape = bg(colors[Math.floorMod(e.color, colors.length)], round ? 80 : 18);
    shape.setStroke(dp(1), 0xffedc477);
    tile.setBackground(shape);
    tile.addView(icon(e, round ? 19 : 23), dp(32), dp(round ? 26 : 34));
    TextView text = new TextView(c);
    text.setText(title(e));
    text.setTextColor(0xffffefd3);
    text.setGravity(Gravity.CENTER);
    text.setTextSize(round ? 11 : 13);
    text.setMaxLines(round ? 1 : 2);
    text.setEllipsize(android.text.TextUtils.TruncateAt.END);
    if (Ui.font != null) text.setTypeface(Ui.font);
    tile.addView(text, new LinearLayout.LayoutParams(-1, -2));
    tile.setPadding(dp(5), 0, dp(5), 0);
    tile.setContentDescription(title(e));
    tile.setFocusable(true);
    tile.setOnClickListener(v -> run.run());
    return tile;
  }
}

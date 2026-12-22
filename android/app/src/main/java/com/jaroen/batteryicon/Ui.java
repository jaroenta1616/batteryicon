package com.jaroen.batteryicon;

import android.content.*;
import android.view.*;
import android.widget.*;

class Ui {
  static String t(Context c, String th, String en) {
    return c.getSharedPreferences("lantern", 0).getBoolean("english", false) ? en : th;
  }

  static boolean dark(Context c) {
    int m = c.getSharedPreferences("lantern", 0).getInt("theme", 0);
    return m == 2 || m == 0 && (c.getResources().getConfiguration().uiMode & 48) == 32;
  }

  static android.graphics.Typeface font;

  static void style(View v) {
    Context c = v.getContext();
    if (font == null) font = android.graphics.Typeface.createFromAsset(c.getAssets(), "noto.ttf");
    if (v instanceof TextView) {
      TextView t = (TextView) v;
      t.setTypeface(font);
      if (!(v instanceof Button) || v instanceof Switch)
        t.setTextColor(dark(c) ? 0xffffe5b0 : 0xff60182a);
    }
    if (v instanceof ViewGroup) {
      ViewGroup g = (ViewGroup) v;
      for (int i = 0; i < g.getChildCount(); i++) style(g.getChildAt(i));
    }
  }
}

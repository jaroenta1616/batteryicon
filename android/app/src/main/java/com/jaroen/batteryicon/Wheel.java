package com.jaroen.batteryicon;

import android.content.*;
import android.graphics.*;
import android.view.*;
import android.widget.*;
import com.jaroen.batteryicon.MenuTree.Entry;
import java.util.List;
import java.util.function.Consumer;

final class Wheel {
  final QuickTools q;
  final BatteryService service;
  final MenuBook book;
  FrameLayout root;
  String parent = "";

  Wheel(QuickTools tools) {
    q = tools;
    service = (BatteryService) q.c;
    book = new MenuBook(service);
  }

  static void preview(MenuBook b, FrameLayout box, List<Entry> list, Consumer<Entry> click) {
    int w = box.getWidth(), h = box.getHeight();
    int size = Math.min(b.dp(72), (int) ((Math.min(w, h) - 8) / 4.2));
    int[][] pos = WheelLayout.place(w, h, w / 2, h / 2, list.size(), size);
    if (pos != null) draw(b, box, list, click, pos, size, null);
  }

  static void draw(
      MenuBook b,
      FrameLayout box,
      List<Entry> list,
      Consumer<Entry> click,
      int[][] pos,
      int size,
      Runnable close) {
    for (int i = 0; i < pos.length; i++) {
      View tile;
      if (i == list.size()) {
        ImageView center = new ImageView(b.c);
        center.setImageBitmap(Mascot.get(b.c, 0));
        center.setBackground(b.bg(0xffffeec9, 90));
        int pad = b.dp(7);
        center.setPadding(pad, pad, pad, pad);
        if (close != null) {
          center.setContentDescription(b.tr("ปิด", "Close"));
          center.setOnClickListener(v -> close.run());
        }
        tile = center;
      } else {
        Entry e = list.get(i);
        tile = b.tile(e, true, () -> click.accept(e));
      }
      FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(size, size);
      lp.leftMargin = pos[i][0] - size / 2;
      lp.topMargin = pos[i][1] - size / 2;
      box.addView(tile, lp);
    }
  }

  void open() {
    root = new FrameLayout(service);
    root.setBackgroundColor(0x651c0d18);
    root.setOnClickListener(v -> q.close());
    root.setFocusableInTouchMode(true);
    root.setOnKeyListener(
        (v, k, event) -> {
          if (k != KeyEvent.KEYCODE_BACK) return false;
          if (event.getAction() == KeyEvent.ACTION_UP) back();
          return true;
        });
    root.addOnLayoutChangeListener(
        (v, l, t, r, b, ol, ot, or, ob) -> {
          if (r - l != or - ol || b - t != ob - ot) v.post(this::show);
        });
    WindowManager.LayoutParams p =
        new WindowManager.LayoutParams(
            -1,
            -1,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            0,
            PixelFormat.TRANSLUCENT);
    q.wm.addView(root, p);
    root.requestFocus();
  }

  void dismiss() {
    if (root != null && root.isAttachedToWindow()) q.wm.removeView(root);
    root = null;
  }

  void back() {
    if (parent.isEmpty()) q.close();
    else {
      parent = book.tree.get(parent).parent;
      show();
    }
  }

  void show() {
    if (root == null || !root.isAttachedToWindow()) return;
    root.removeAllViews();
    int w = root.getWidth(), h = root.getHeight();
    List<Entry> list = book.visible(parent);
    if (parent.isEmpty()
        && !list.isEmpty()
        && book.prefs.getBoolean("radial", true)
        && service.getResources().getConfiguration().fontScale <= 1.35f) {
      int[] lantern = new int[2], origin = new int[2];
      service.icon.getLocationOnScreen(lantern);
      root.getLocationOnScreen(origin);
      int x = lantern[0] - origin[0] + service.icon.getWidth() / 2,
          y = lantern[1] - origin[1] + service.icon.getHeight() / 2;
      for (int d = 76; d >= 64; d -= 4) {
        int size = book.dp(d);
        int[][] pos = WheelLayout.place(w, h, x, y, list.size(), size);
        if (pos != null) {
          draw(book, root, list, this::execute, pos, size, q::close);
          return;
        }
      }
    }
    grid(list, w, h);
  }

  void grid(List<Entry> entries, int w, int h) {
    LinearLayout sheet = new LinearLayout(service);
    sheet.setOrientation(1);
    sheet.setClickable(true);
    sheet.setBackground(book.bg(Ui.dark(service) ? 0xff302129 : 0xfffff7e6, 22));
    int m = book.dp(10);
    sheet.setPadding(m, m, m, m);
    LinearLayout bar = new LinearLayout(service);
    bar.setGravity(Gravity.CENTER_VERTICAL);
    sheet.addView(bar);
    if (!parent.isEmpty()) {
      Button up = new Button(service);
      up.setText("‹");
      up.setTextSize(22);
      up.setContentDescription(book.tr("ย้อนกลับ", "Back"));
      up.setOnClickListener(v -> back());
      bar.addView(up, book.dp(48), book.dp(48));
    }
    TextView heading = new TextView(service);
    heading.setGravity(Gravity.CENTER);
    heading.setTextSize(17);
    heading.setText(
        parent.isEmpty() ? book.tr("เมนูของฉัน", "My menu") : book.title(book.tree.get(parent)));
    heading.setMaxLines(2);
    Ui.style(heading);
    bar.addView(heading, new LinearLayout.LayoutParams(0, -2, 1));
    Button close = new Button(service);
    close.setText("×");
    close.setContentDescription(book.tr("ปิด", "Close"));
    close.setOnClickListener(v -> q.close());
    bar.addView(close, book.dp(48), book.dp(48));
    ScrollView scroll = new ScrollView(service);
    LinearLayout rows = new LinearLayout(service);
    rows.setOrientation(1);
    scroll.addView(rows);
    sheet.addView(scroll, new LinearLayout.LayoutParams(-1, -2));
    int width = Math.min(w - 2 * m, book.dp(520));
    int cols = Math.max(1, Math.min(4, (width - 2 * m) / book.dp(97)));
    if (entries.isEmpty()) {
      Button add = new Button(service);
      add.setText(book.tr("ยังไม่มีรายการ • จัดการเมนู", "Empty • Manage menu"));
      add.setOnClickListener(v -> q.launch(new Intent(service, MenuAdmin.class)));
      rows.addView(add);
    }
    for (int i = 0; i < entries.size(); i += cols) {
      LinearLayout row = new LinearLayout(service);
      rows.addView(row);
      for (int j = 0; j < cols; j++) {
        Entry e = i + j < entries.size() ? entries.get(i + j) : null;
        View tile = e == null ? new Space(service) : book.tile(e, false, () -> execute(e));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, book.dp(96), 1);
        lp.setMargins(5, 5, 5, 5);
        row.addView(tile, lp);
      }
    }
    FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(width, -2, Gravity.CENTER);
    lp.topMargin = lp.bottomMargin = m;
    root.addView(sheet, lp);
  }

  void execute(Entry e) {
    if (e.kind.equals("folder")) {
      parent = e.id;
      if (root == null) {
        q.wheel = this;
        open();
      } else show();
      return;
    }
    q.close();
    switch (e.kind) {
      case "tool":
        q.runTool(e.target);
        break;
      case "web":
        if (!MenuTree.web(e.target)) return;
        Intent web =
            new Intent(Intent.ACTION_VIEW, android.net.Uri.parse(e.target))
                .addCategory(Intent.CATEGORY_BROWSABLE);
        if (e.tab) {
          android.os.Bundle extra = new android.os.Bundle();
          extra.putBinder("android.support.customtabs.extra.SESSION", null);
          web.putExtras(extra);
        }
        q.launch(web);
        break;
      case "app":
        q.launch(service.getPackageManager().getLaunchIntentForPackage(e.target));
        break;
      case "note":
        org.json.JSONArray notes = q.notes();
        for (int i = 0; i < notes.length(); i++)
          if (notes.optJSONObject(i) != null
              && !e.target.isEmpty()
              && e.target.equals(notes.optJSONObject(i).optString("uuid"))) {
            q.editNote(i);
            return;
          }
        Toast.makeText(service, book.tr("ไม่พบโน้ตนี้แล้ว", "Note no longer available"), 0).show();
    }
  }
}

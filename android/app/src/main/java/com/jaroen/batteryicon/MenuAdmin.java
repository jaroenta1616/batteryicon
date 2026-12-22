package com.jaroen.batteryicon;

import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.graphics.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import com.jaroen.batteryicon.MenuTree.Entry;
import java.util.*;
import org.json.*;

public final class MenuAdmin extends Activity {
  MenuBook book;
  MenuTree tree;
  String parent = "";
  LinearLayout body;
  Entry draft;

  String tr(String th, String en) {
    return book.tr(th, en);
  }

  int dp(int n) {
    return book.dp(n);
  }

  void say(String message) {
    Toast.makeText(this, message, Toast.LENGTH_LONG).show();
  }

  protected void onCreate(Bundle state) {
    super.onCreate(state);
    setTheme(
        Ui.dark(this)
            ? android.R.style.Theme_Material_NoActionBar
            : android.R.style.Theme_Material_Light_NoActionBar);
    book = new MenuBook(this);
    tree = book.tree;
    getWindow().setStatusBarColor(0xff701b30);
    if (state != null) {
      parent = state.getString("folder", "");
      if (tree.get(parent) == null) parent = "";
      if (state.containsKey("draft"))
        try {
          draft = new Entry(new JSONObject(state.getString("draft")));
        } catch (Exception ignored) {
        }
    }
    render();
    if (state == null && getIntent().getBooleanExtra("addWeb", false)) addWeb();
  }

  protected void onSaveInstanceState(Bundle b) {
    super.onSaveInstanceState(b);
    b.putString("folder", parent);
    if (draft != null) b.putString("draft", draft.json().toString());
  }

  void back() {
    if (parent.isEmpty()) finish();
    else {
      parent = tree.get(parent).parent;
      render();
    }
  }

  public void onBackPressed() {
    back();
  }

  LinearLayout stack() {
    LinearLayout l = new LinearLayout(this);
    l.setOrientation(1);
    return l;
  }

  TextView label(String value, int size) {
    TextView t = new TextView(this);
    t.setText(value);
    t.setTextSize(size);
    t.setPadding(dp(6), dp(6), dp(6), dp(6));
    return t;
  }

  Button action(String title, Runnable run) {
    Button b = new Button(this);
    b.setAllCaps(false);
    b.setText(title);
    b.setTextColor(0xffffeac0);
    b.setBackground(book.bg(0xff7c2035, 13));
    b.setMinHeight(dp(48));
    b.setPadding(dp(8), dp(6), dp(8), dp(6));
    b.setOnClickListener(v -> run.run());
    Ui.style(b);
    return b;
  }

  void add(LinearLayout l, View child) {
    LinearLayout.LayoutParams lp =
        l.getOrientation() == 0
            ? new LinearLayout.LayoutParams(0, -2, 1)
            : new LinearLayout.LayoutParams(-1, -2);
    lp.setMargins(dp(3), dp(4), dp(3), dp(4));
    l.addView(child, lp);
  }

  void changed() {
    book.persist();
    render();
  }

  void limit() {
    say(
        tr(
            "วงหลักเต็ม 8 รายการแล้ว ลองซ่อนหรือย้ายเข้าหมวด",
            "Eight slots in use. Hide or move an item first."));
  }

  String root() {
    return tr("วงหลัก", "Main wheel");
  }

  void render() {
    boolean main = parent.isEmpty();
    ScrollView sc = new ScrollView(this);
    sc.setBackgroundColor(Ui.dark(this) ? 0xff24181e : 0xfffff5e5);
    body = stack();
    int margin = Math.max(dp(12), (getResources().getDisplayMetrics().widthPixels - dp(610)) / 2);
    body.setPadding(margin, dp(14), margin, dp(32));
    sc.addView(body);
    setContentView(sc);
    body.addView(label(tr("ตั้งค่าเมนูโคมจิ๋ว", "Menu setup"), 22));
    LinearLayout bar = new LinearLayout(this);
    body.addView(bar);
    add(
        bar,
        action(main ? tr("‹  ตั้งค่า", "‹  Setup") : tr("‹  ย้อนกลับ", "‹  Back"), this::back));
    add(bar, action(tr("＋ เพิ่มเมนู", "＋ Add item"), this::create));
    Button web = action(tr("＋ เพิ่มลิงก์ URL / Web App", "＋ Add URL / Web App"), this::addWeb);
    web.setBackgroundResource(R.drawable.menu_button);
    web.setBackgroundTintList(null);
    web.setPadding(dp(14), dp(10), dp(14), dp(10));
    web.setTextSize(16);
    web.setTextColor(0xff591326);
    web.setCompoundDrawablesRelativeWithIntrinsicBounds(0, 0, R.drawable.open_setup, 0);
    add(body, web);
    List<Entry> visible = book.visible(parent);
    body.addView(
        label(
            main
                ? root()
                    + "   "
                    + tree.children("").stream().filter(x -> !x.hidden).count()
                    + " / 8"
                : book.title(tree.get(parent)) + "   ·   " + visible.size(),
            21));
    if (main && !visible.isEmpty() && book.prefs.getBoolean("radial", true)) {
      FrameLayout preview = new FrameLayout(this);
      preview.setBackground(book.bg(Ui.dark(this) ? 0xff37222c : 0xfff7e8d1, 24));
      body.addView(preview, new LinearLayout.LayoutParams(-1, dp(302)));
      preview.addOnLayoutChangeListener(
          (v, l, t, r, b, ol, ot, or, ob) -> {
            if (r - l != or - ol || b - t != ob - ot)
              preview.post(
                  () -> {
                    if (preview.isAttachedToWindow()) {
                      preview.removeAllViews();
                      Wheel.preview(book, preview, visible, this::select);
                    }
                  });
          });
    }
    body.addView(
        label(
            tr(
                "แตะชื่อเพื่อเปิดหมวดหรือแก้ไข • กดค้างแล้วลากเพื่อเรียง • ⋮ ตัวเลือก",
                "Tap to open or edit • Hold and drag to sort • ⋮ Options"),
            14));
    Entry favorite = book.favorite();
    if (main)
      body.addView(
          label(
              tr("แตะโคมสองครั้ง  ·  ", "Double tap  ·  ")
                  + (favorite == null
                      ? tr("เลือกด้วย ★ ในตัวเลือก", "Choose ★ in options")
                      : book.title(favorite)),
              14));
    if (tree.children(parent).isEmpty())
      body.addView(
          label(tr("ยังไม่มีรายการ แตะ ＋ เพิ่มเมนู", "Empty folder. Tap ＋ Add item."), 16));
    for (Entry e : tree.children(parent)) {
      LinearLayout row = new LinearLayout(this);
      row.setGravity(Gravity.CENTER_VERTICAL);
      row.setPadding(dp(8), dp(5), dp(4), dp(5));
      row.setBackground(book.bg(Ui.dark(this) ? 0xff3e2931 : 0xfffffdf7, 16));
      View icon = book.icon(e, 21);
      icon.setBackground(
          book.bg(MenuBook.colors[Math.floorMod(e.color, MenuBook.colors.length)], 14));
      row.addView(icon, dp(44), dp(44));
      LinearLayout lines = stack();
      lines.addView(label((e.star ? "★  " : "") + book.title(e), 16));
      String sub =
          e.kind.equals("folder")
              ? tr("เปิดหมวด", "Open folder") + "  ›  " + tree.children(e.id).size()
              : e.kind.equals("web")
                  ? e.target
                  : e.kind.equals("app")
                      ? e.target
                      : e.kind.equals("tool") ? book.toolName(e.target) : tr("โน้ต", "Note");
      TextView desc =
          label(
              e.hidden
                  ? tr("ซ่อนอยู่", "Hidden")
                  : !book.enabled(e) ? tr("ปิดในหมวดเครื่องมือ", "Disabled in Tools") : sub,
              12);
      desc.setMaxLines(1);
      desc.setEllipsize(android.text.TextUtils.TruncateAt.END);
      lines.addView(desc);
      row.addView(lines, new LinearLayout.LayoutParams(0, -2, 1));
      Button more = action("⋮", () -> options(e));
      more.setContentDescription(tr("ตัวเลือก ", "Options ") + book.title(e));
      row.addView(more, dp(48), dp(48));
      row.setOnClickListener(v -> select(e));
      row.setOnLongClickListener(
          v ->
              v.startDragAndDrop(
                  ClipData.newPlainText("menu", e.id), new View.DragShadowBuilder(v), e, 0));
      row.setOnDragListener(
          (v, ev) -> {
            if (!(ev.getLocalState() instanceof Entry)) return false;
            switch (ev.getAction()) {
              case DragEvent.ACTION_DRAG_ENTERED:
                v.setAlpha(.6f);
                break;
              case DragEvent.ACTION_DROP:
                tree.reorder((Entry) ev.getLocalState(), e);
                changed();
                break;
              case DragEvent.ACTION_DRAG_EXITED:
              case DragEvent.ACTION_DRAG_ENDED:
                v.setAlpha(1);
            }
            return true;
          });
      add(body, row);
    }
    Ui.style(body);
  }

  void select(Entry e) {
    if ("folder".equals(e.kind)) {
      parent = e.id;
      render();
    } else options(e);
  }

  void choose(String title, String[] labels, java.util.function.IntConsumer handler) {
    new AlertDialog.Builder(this)
        .setTitle(title)
        .setItems(labels, (d, i) -> handler.accept(i))
        .setNegativeButton(android.R.string.cancel, null)
        .show();
  }

  void options(Entry e) {
    choose(
        book.title(e),
        new String[] {
          tr("แก้ไขชื่อ ไอคอน สี และปลายทาง", "Edit item"),
          e.hidden ? tr("แสดง", "Show") : tr("ซ่อน", "Hide"),
          e.star
              ? tr("เลิกใช้แตะสองครั้ง", "Remove favorite")
              : tr("★ เปิดด้วยการแตะสองครั้ง", "★ Double-tap favorite"),
          tr("ย้ายไปหมวดอื่น", "Move to folder"),
          tr("เลื่อนขึ้น", "Move up"),
          tr("เลื่อนลง", "Move down"),
          tr("ลบ", "Delete")
        },
        i -> {
          Entry copy = new Entry(e.json());
          switch (i) {
            case 0:
              edit(copy);
              return;
            case 1:
              copy.hidden = !e.hidden;
              if (!tree.save(copy)) {
                limit();
                return;
              }
              break;
            case 2:
              copy.star = !e.star;
              tree.save(copy);
              break;
            case 3:
              move(e);
              return;
            case 4:
            case 5:
              List<Entry> siblings = tree.children(parent);
              int pos = siblings.indexOf(e) + (i == 4 ? -1 : 1);
              if (pos >= 0 && pos < siblings.size()) tree.reorder(e, siblings.get(pos));
              break;
            case 6:
              new AlertDialog.Builder(this)
                  .setTitle(book.title(e))
                  .setMessage(
                      tr(
                          "ลบรายการนี้และเมนูย่อยทั้งหมดหรือไม่",
                          "Delete this item and all its children?"))
                  .setNegativeButton(android.R.string.cancel, null)
                  .setPositiveButton(
                      tr("ลบ", "Delete"),
                      (d, w) -> {
                        tree.delete(e);
                        changed();
                      })
                  .show();
              return;
          }
          changed();
        });
  }

  void move(Entry e) {
    List<String> ids = new ArrayList<>(), paths = new ArrayList<>();
    ids.add("");
    paths.add(root());
    for (Entry folder : tree.items)
      if ("folder".equals(folder.kind) && tree.fits(e, folder.id)) {
        String path = book.title(folder);
        Entry p = tree.get(folder.parent);
        while (p != null) {
          path = book.title(p) + " › " + path;
          p = tree.get(p.parent);
        }
        ids.add(folder.id);
        paths.add(path);
      }
    choose(
        tr("ย้ายไป", "Move to"),
        paths.toArray(new String[0]),
        i -> {
          if (tree.move(e, ids.get(i))) changed();
          else limit();
        });
  }

  void addWeb() {
    Entry e = new Entry();
    e.kind = "web";
    e.parent = parent;
    if (!tree.fits(e, parent)) {
      limit();
      return;
    }
    edit(e);
  }

  void create() {
    Entry e = new Entry();
    e.parent = parent;
    if (!tree.fits(e, parent)) {
      limit();
      return;
    }
    choose(
        tr("เพิ่มเมนู", "Add item"),
        new String[] {
          tr("📁  หมวดเมนูย่อย", "📁  Folder"),
          tr("🌐  เว็บไซต์ / Web App", "🌐  Website / Web App"),
          tr("📱  แอปในเครื่อง", "📱  Installed app"),
          tr("🛠  เครื่องมือโคมจิ๋ว", "🛠  Tools"),
          tr("📝  โน้ตเฉพาะรายการ", "📝  Specific note")
        },
        i -> {
          e.kind = new String[] {"folder", "web", "app", "tool", "note"}[i];
          destination(e);
        });
  }

  void destination(Entry e) {
    switch (e.kind) {
      case "tool":
        String[] names = new String[MenuBook.tools.length];
        for (int i = 0; i < names.length; i++) names[i] = book.toolName(MenuBook.tools[i]);
        choose(
            tr("เลือกเครื่องมือ", "Select tool"),
            names,
            i -> {
              e.target = MenuBook.tools[i];
              edit(e);
            });
        break;
      case "app":
        PackageManager pm = getPackageManager();
        List<ResolveInfo> list =
            pm.queryIntentActivities(
                new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0);
        list.sort(new ResolveInfo.DisplayNameComparator(pm));
        String[] apps = new String[list.size()];
        for (int i = 0; i < apps.length; i++) apps[i] = list.get(i).loadLabel(pm).toString();
        choose(
            tr("เลือกแอป", "Select app"),
            apps,
            i -> {
              e.name = apps[i];
              e.target = list.get(i).activityInfo.packageName;
              edit(e);
            });
        break;
      case "note":
        try {
          JSONArray notes = new JSONArray(book.data.getString("notes", "[]"));
          if (notes.length() == 0) {
            say(tr("สร้างโน้ตก่อน", "Create a note first"));
            return;
          }
          String[] titles = new String[notes.length()];
          for (int i = 0; i < titles.length; i++) {
            JSONObject n = notes.getJSONObject(i);
            titles[i] = n.optString("title");
            if (titles[i].isEmpty()) titles[i] = tr("โน้ต ", "Note ") + (i + 1);
            if (n.optString("uuid").isEmpty()) n.put("uuid", UUID.randomUUID().toString());
          }
          book.data.edit().putString("notes", notes.toString()).apply();
          choose(
              tr("เลือกโน้ต", "Select note"),
              titles,
              i -> {
                e.name = titles[i];
                e.target = notes.optJSONObject(i).optString("uuid");
                edit(e);
              });
        } catch (Exception ex) {
          say(tr("อ่านโน้ตไม่ได้", "Unable to read notes"));
        }
        break;
      default:
        edit(e);
    }
  }

  void edit(Entry e) {
    LinearLayout form = stack();
    form.setPadding(dp(18), dp(8), dp(18), dp(12));
    ScrollView sc = new ScrollView(this);
    sc.addView(form);
    EditText name = new EditText(this);
    name.setSingleLine();
    name.setHint(e.kind.equals("tool") ? book.toolName(e.target) : tr("ชื่อเมนู", "Label"));
    name.setText(e.name);
    form.addView(name);
    EditText url = new EditText(this);
    CheckBox tab = new CheckBox(this);
    if ("web".equals(e.kind)) {
      form.addView(label(tr("ลิงก์เว็บไซต์ (URL)", "Website URL"), 14));
      url.setSingleLine();
      url.setInputType(
          android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_URI);
      url.setHint("https://…");
      url.setText(e.target);
      form.addView(url);
      tab.setText(tr("เปิดเป็นแท็บในแอป (ถ้ารองรับ)", "Use Custom Tab when available"));
      tab.setChecked(e.tab);
      form.addView(tab);
    }
    Runnable capture =
        () -> {
          e.name = name.getText().toString().trim();
          if ("web".equals(e.kind)) {
            e.target = url.getText().toString().trim();
            e.tab = tab.isChecked();
          }
        };
    AlertDialog dialog =
        new AlertDialog.Builder(this)
            .setTitle(
                "web".equals(e.kind)
                    ? tr("ลิงก์ URL / Web App", "URL / Web App")
                    : tr("ตั้งค่าเมนู", "Menu item"))
            .setView(sc)
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(tr("บันทึก", "Save"), null)
            .create();
    if (!e.kind.equals("web") && !e.kind.equals("folder"))
      add(
          form,
          action(
              tr("เปลี่ยนปลายทาง", "Change target"),
              () -> {
                capture.run();
                dialog.dismiss();
                destination(e);
              }));
    LinearLayout preview = new LinearLayout(this);
    preview.setGravity(Gravity.CENTER);
    form.addView(preview);
    Runnable refresh =
        () -> {
          preview.removeAllViews();
          View icon = book.icon(e, 30);
          icon.setBackground(book.bg(MenuBook.colors[Math.floorMod(e.color, 6)], 24));
          preview.addView(icon, dp(62), dp(62));
        };
    refresh.run();
    LinearLayout colors = new LinearLayout(this);
    form.addView(colors);
    for (int i = 0; i < MenuBook.colors.length; i++) {
      int index = i;
      Button color =
          action(
              "•",
              () -> {
                e.color = index;
                refresh.run();
              });
      color.setContentDescription(tr("สี ", "Color ") + (i + 1));
      color.setBackground(book.bg(MenuBook.colors[i], 16));
      add(colors, color);
    }
    HorizontalScrollView icons = new HorizontalScrollView(this);
    LinearLayout choices = new LinearLayout(this);
    icons.addView(choices);
    form.addView(icons);
    for (String glyph : MenuBook.symbols) {
      Button b =
          action(
              glyph,
              () -> {
                e.icon = glyph;
                e.image = "";
                refresh.run();
              });
      choices.addView(b, dp(48), dp(48));
    }
    add(
        form,
        action(
            tr("ใช้รูปจากเครื่อง", "Use a local image"),
            () -> {
              capture.run();
              draft = e;
              dialog.dismiss();
              startActivityForResult(
                  new Intent(Intent.ACTION_OPEN_DOCUMENT)
                      .addCategory(Intent.CATEGORY_OPENABLE)
                      .setType("image/*")
                      .putExtra(Intent.EXTRA_LOCAL_ONLY, true),
                  81);
            }));
    Ui.style(form);
    dialog.show();
    dialog
        .getButton(AlertDialog.BUTTON_POSITIVE)
        .setOnClickListener(
            v -> {
              capture.run();
              if (e.name.isEmpty() && !e.kind.equals("tool")) {
                name.setError(tr("ใส่ชื่อเมนู", "Name required"));
                return;
              }
              if (e.kind.equals("web") && !MenuTree.web(e.target)) {
                url.setError(
                    tr("ใส่ลิงก์ http:// หรือ https://", "Use an http:// or https:// URL"));
                return;
              }
              if (!tree.save(e)) {
                limit();
                return;
              }
              if (!e.hidden && !book.enabled(e))
                say(
                    tr(
                        "เปิดเครื่องมือนี้ในหน้าตั้งค่าเพื่อให้แสดงในเมนู",
                        "Enable this tool in Setup to show it"));
              dialog.dismiss();
              changed();
            });
  }

  protected void onActivityResult(int r, int status, Intent data) {
    super.onActivityResult(r, status, data);
    if (r != 81 || draft == null) return;
    if (status == RESULT_OK && data != null)
      try {
        BitmapFactory.Options opts = new BitmapFactory.Options();
        opts.inJustDecodeBounds = true;
        try (java.io.InputStream in = getContentResolver().openInputStream(data.getData())) {
          BitmapFactory.decodeStream(in, null, opts);
        }
        if (opts.outWidth < 1 || opts.outHeight < 1) throw new java.io.IOException();
        opts.inJustDecodeBounds = false;
        opts.inSampleSize = 1;
        while (Math.max(opts.outWidth, opts.outHeight) / opts.inSampleSize > 256)
          opts.inSampleSize *= 2;
        try (java.io.InputStream in = getContentResolver().openInputStream(data.getData())) {
          Bitmap b = BitmapFactory.decodeStream(in, null, opts);
          java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
          Bitmap.createScaledBitmap(b, 96, 96, true).compress(Bitmap.CompressFormat.PNG, 100, out);
          draft.image =
              android.util.Base64.encodeToString(out.toByteArray(), android.util.Base64.NO_WRAP);
        }
      } catch (Exception ex) {
        say(tr("อ่านรูปไม่ได้", "Cannot load image"));
      }
    Entry e = draft;
    draft = null;
    edit(e);
  }
}

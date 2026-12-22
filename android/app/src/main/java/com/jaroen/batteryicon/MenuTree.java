package com.jaroen.batteryicon;

import java.net.URI;
import java.util.*;
import org.json.JSONArray;
import org.json.JSONObject;

/** Flat records keep links stable when a folder moves. Empty parent is the wheel. */
final class MenuTree {
  static final String KEY = "shortcuts";
  static final int MAX = 8;

  static final class Entry {
    String id = UUID.randomUUID().toString(),
        parent = "",
        kind = "folder",
        name = "",
        target = "",
        icon = "",
        image = "";
    int color = 0;
    boolean hidden, star, tab;

    Entry() {}

    Entry(JSONObject o) {
      id = o.optString("id");
      parent = o.optString("parent");
      kind = o.optString("kind");
      name = o.optString("name");
      target = o.optString("target");
      icon = o.optString("icon");
      image = o.optString("image");
      color = o.optInt("color");
      hidden = o.optBoolean("hidden");
      star = o.optBoolean("star");
      tab = o.optBoolean("tab");
    }

    JSONObject json() {
      try {
        return new JSONObject()
            .put("id", id)
            .put("parent", parent)
            .put("kind", kind)
            .put("name", name)
            .put("target", target)
            .put("icon", icon)
            .put("image", image)
            .put("color", color)
            .put("hidden", hidden)
            .put("star", star)
            .put("tab", tab);
      } catch (Exception e) {
        throw new IllegalStateException(e);
      }
    }
  }

  final ArrayList<Entry> items = new ArrayList<>();

  Entry get(String id) {
    for (Entry e : items) if (e.id.equals(id)) return e;
    return null;
  }

  List<Entry> children(String parent) {
    List<Entry> out = new ArrayList<>();
    for (Entry e : items) if (e.parent.equals(parent)) out.add(e);
    return out;
  }

  boolean under(String parent, String id) {
    while (!parent.isEmpty()) {
      if (parent.equals(id)) return true;
      Entry p = get(parent);
      if (p == null) return false;
      parent = p.parent;
    }
    return false;
  }

  boolean fits(Entry item, String dest) {
    if (!dest.isEmpty()) {
      Entry folder = get(dest);
      return folder != null && folder.kind.equals("folder") && !under(dest, item.id);
    }
    int n = 0;
    for (Entry e : items) if (e.parent.isEmpty() && !e.hidden && !e.id.equals(item.id)) n++;
    return item.hidden || n < MAX;
  }

  boolean save(Entry e) {
    if (!fits(e, e.parent)) return false;
    Entry old = get(e.id);
    if (e.star) for (Entry item : items) item.star = false;
    if (old == null) items.add(e);
    else items.set(items.indexOf(old), e);
    return true;
  }

  boolean move(Entry e, String parent) {
    if (!fits(e, parent)) return false;
    items.remove(e);
    e.parent = parent;
    items.add(e);
    return true;
  }

  void reorder(Entry from, Entry to) {
    if (!from.parent.equals(to.parent)) return;
    int pos = items.indexOf(to);
    items.remove(from);
    items.add(pos, from);
  }

  void delete(Entry e) {
    HashSet<String> ids = new HashSet<>();
    ids.add(e.id);
    for (Entry x : items) if (under(x.parent, e.id)) ids.add(x.id);
    items.removeIf(x -> ids.contains(x.id));
  }

  static boolean web(String url) {
    try {
      URI u = new URI(url);
      return ("https".equalsIgnoreCase(u.getScheme()) || "http".equalsIgnoreCase(u.getScheme()))
          && u.getHost() != null
          && u.getUserInfo() == null;
    } catch (Exception e) {
      return false;
    }
  }

  String encode() {
    JSONArray a = new JSONArray();
    for (Entry e : items) a.put(e.json());
    return a.toString();
  }

  static MenuTree parse(String raw) throws Exception {
    MenuTree tree = new MenuTree();
    JSONArray a = new JSONArray(raw);
    HashMap<String, Entry> index = new HashMap<>();
    int roots = 0;
    for (int i = 0; i < a.length(); i++) {
      Entry e = new Entry(a.getJSONObject(i));
      if (e.id.isEmpty()
          || index.put(e.id, e) != null
          || !e.kind.matches("folder|tool|app|web|note")
          || e.kind.equals("web") && !web(e.target)
          || e.image.length() > 60000
          || e.parent.isEmpty() && !e.hidden && ++roots > MAX)
        throw new IllegalArgumentException("Invalid menu entry");
      tree.items.add(e);
    }
    HashSet<String> checked = new HashSet<>();
    for (Entry e : tree.items) {
      HashSet<String> path = new HashSet<>();
      while (!e.parent.isEmpty() && !checked.contains(e.id)) {
        if (!path.add(e.id)) throw new IllegalArgumentException("Menu cycle");
        e = index.get(e.parent);
        if (e == null || !e.kind.equals("folder"))
          throw new IllegalArgumentException("Missing folder");
      }
      checked.addAll(path);
    }
    return tree;
  }
}

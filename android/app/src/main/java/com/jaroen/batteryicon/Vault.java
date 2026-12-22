package com.jaroen.batteryicon;

import android.app.*;
import android.content.*;
import android.database.Cursor;
import android.net.Uri;
import android.provider.DocumentsContract;
import android.provider.DocumentsContract.Document;
import java.io.*;
import java.util.*;
import org.json.*;

public class Vault extends Application
    implements SharedPreferences.OnSharedPreferenceChangeListener {
  SharedPreferences settings, data, state;
  final java.util.concurrent.ScheduledExecutorService worker =
      java.util.concurrent.Executors.newSingleThreadScheduledExecutor();
  java.util.concurrent.ScheduledFuture<?> task;

  public void onCreate() {
    super.onCreate();
    settings = getSharedPreferences("lantern", 0);
    data = getSharedPreferences("tools", 0);
    state = getSharedPreferences("local", 0);
    settings.registerOnSharedPreferenceChangeListener(this);
    data.registerOnSharedPreferenceChangeListener(this);
    if (state.getBoolean("dirty", false)) changed();
  }

  public void onSharedPreferenceChanged(SharedPreferences p, String k) {
    changed();
  }

  synchronized void changed() {
    if (!state.contains("tree")) return;
    state.edit().putBoolean("dirty", true).apply();
    if (task != null) task.cancel(false);
    String tree = state.getString("tree", "");
    task = worker.schedule(() -> save(tree), 2, java.util.concurrent.TimeUnit.SECONDS);
  }

  static Uri root(Uri u) throws Exception {
    String id = DocumentsContract.getTreeDocumentId(u);
    if (!"com.android.externalstorage.documents".equals(u.getAuthority())
        || !id.matches("primary:Documents(/KomJiw Notes(/[^/]+)?)?"))
      throw new IOException("Select internal Documents / KomJiw Notes");
    return DocumentsContract.buildDocumentUriUsingTree(u, id);
  }

  Uri child(Uri dir, String name) throws Exception {
    Uri list =
        DocumentsContract.buildChildDocumentsUriUsingTree(
            dir, DocumentsContract.getDocumentId(dir));
    try (Cursor c =
        getContentResolver()
            .query(
                list,
                new String[] {Document.COLUMN_DOCUMENT_ID, Document.COLUMN_DISPLAY_NAME},
                null,
                null,
                null)) {
      while (c.moveToNext())
        if (name.equals(c.getString(1)))
          return DocumentsContract.buildDocumentUriUsingTree(dir, c.getString(0));
    }
    return null;
  }

  Uri make(Uri dir, String name, String type) throws Exception {
    Uri u = DocumentsContract.createDocument(getContentResolver(), dir, type, name);
    if (u == null) throw new IOException(name);
    return u;
  }

  Uri folder(Uri u) throws Exception {
    Uri d = root(u);
    if (DocumentsContract.getDocumentId(d).equals("primary:Documents")) {
      Uri sub = child(d, "KomJiw Notes");
      return sub == null ? make(d, "KomJiw Notes", Document.MIME_TYPE_DIR) : sub;
    }
    return d;
  }

  void write(Uri u, byte[] bytes) throws Exception {
    try (OutputStream o = getContentResolver().openOutputStream(u, "wt")) {
      o.write(bytes);
    }
  }

  byte[] read(Uri u) throws Exception {
    try (InputStream in = getContentResolver().openInputStream(u);
        ByteArrayOutputStream out = new ByteArrayOutputStream()) {
      byte[] b = new byte[8192];
      int n;
      while ((n = in.read(b)) != -1) {
        out.write(b, 0, n);
        if (out.size() > 50000000) throw new IOException();
      }
      return out.toByteArray();
    }
  }

  JSONObject config() throws Exception {
    JSONObject o = new JSONObject(settings.getAll());
    o.remove("favorite");
    o.remove("profile");
    return o;
  }

  void save(String tree) {
    if (!tree.equals(state.getString("tree", ""))) return;
    try {
      Uri base = folder(Uri.parse(tree));
      String name =
          new java.text.SimpleDateFormat("yyyyMMdd-HHmmss-SSS", Locale.US).format(new Date());
      Uri d = make(base, name, Document.MIME_TYPE_DIR);
      JSONObject notes = new JSONObject(), alarms = new JSONObject();
      for (Map.Entry<String, ?> e : data.getAll().entrySet())
        (e.getKey().startsWith("alarm_") || e.getKey().equals("history") ? alarms : notes)
            .put(e.getKey(), e.getValue());
      Uri images = make(d, "images", Document.MIME_TYPE_DIR);
      for (int i = 0; i < 5; i++) {
        File f = new File(getFilesDir(), i + ".png");
        if (f.exists())
          write(
              make(images, f.getName(), "image/png"), java.nio.file.Files.readAllBytes(f.toPath()));
      }
      write(make(d, "notes.json", "application/json"), notes.toString().getBytes("UTF-8"));
      write(make(d, "reminders.json", "application/json"), alarms.toString().getBytes("UTF-8"));
      write(
          make(d, "settings.json", "application/json"),
          new JSONObject(settings.getAll()).toString().getBytes("UTF-8"));
      write(make(d, "complete.txt", "text/plain"), "KomJiw 1".getBytes());
      if (tree.equals(state.getString("tree", ""))) {
        JSONArray copies = new JSONArray(state.getString("copies", "[]"));
        copies.put(d.toString());
        while (copies.length() > 5) {
          Uri old = Uri.parse(copies.getString(0));
          if (!DocumentsContract.deleteDocument(getContentResolver(), old)) break;
          copies.remove(0);
        }
        state
            .edit()
            .putString("copies", copies.toString())
            .putString("status", name)
            .putBoolean("dirty", false)
            .apply();
      }
    } catch (Exception ex) {
      state.edit().putString("status", "Backup failed").apply();
    }
  }

  static void validate(JSONObject cfg) throws Exception {
    Iterator<String> it = cfg.keys();
    while (it.hasNext()) {
      String k = it.next();
      Object v = cfg.get(k);
      if (k.matches("order|favorite|profile")) {
        if (!(v instanceof String)) throw new IOException(k);
      } else if (k.matches(
          "face|stroke|ringAlpha|theme|size|sleepSize|offset|glow|opacity|badgeOpacity|badgeSize|[mb][xy]|rest|care.*Minutes|mealTime|bedTime|chargeTarget|lowTarget|heatTarget")) {
        if (!(v instanceof Integer) || Math.abs((long) (int) v) > 100000) throw new IOException(k);
      } else if (!(v instanceof Boolean)) throw new IOException(k);
    }
  }

  static void validateData(JSONObject data) throws Exception {
    if (data.has(MenuTree.KEY)) MenuTree.parse(data.getString(MenuTree.KEY));
    for (String k : new String[] {"notes", "todo", "history"})
      if (data.has(k)) new JSONArray(data.getString(k));
    Iterator<String> it = data.keys();
    while (it.hasNext()) {
      String key = it.next();
      if (key.startsWith("alarm_")) {
        Integer.parseInt(key.substring(6));
        JSONObject a = new JSONObject(data.getString(key));
        a.getLong("when");
        a.getString("msg");
      }
    }
  }

  static void replace(SharedPreferences p, JSONObject obj) throws Exception {
    SharedPreferences.Editor ed = p.edit().clear();
    Iterator<String> keys = obj.keys();
    while (keys.hasNext()) {
      String k = keys.next();
      Object v = obj.get(k);
      if (v instanceof Boolean) ed.putBoolean(k, (Boolean) v);
      else if (v instanceof Integer) ed.putInt(k, (Integer) v);
      else if (v instanceof Long) ed.putLong(k, (Long) v);
      else if (v instanceof String) ed.putString(k, (String) v);
    }
    ed.apply();
  }

  JSONObject json(Uri d, String name) throws Exception {
    return new JSONObject(new String(read(child(d, name)), "UTF-8"));
  }

  void restore(Uri u) throws Exception {
    Uri d = root(u);
    if (child(d, "complete.txt") == null) throw new IOException("Select a completed snapshot");
    JSONObject cfg = json(d, "settings.json"),
        notes = json(d, "notes.json"),
        alarms = json(d, "reminders.json");
    Iterator<String> keys = alarms.keys();
    while (keys.hasNext()) {
      String k = keys.next();
      notes.put(k, alarms.get(k));
    }
    validate(cfg);
    validateData(notes);
    Uri images = child(d, "images");
    File[] tmp = new File[5];
    for (int i = 0; i < 5; i++) {
      Uri image = child(images, i + ".png");
      if (image != null) {
        tmp[i] = new File(getCacheDir(), i + ".png");
        java.nio.file.Files.write(tmp[i].toPath(), read(image));
      }
    }
    state.edit().remove("tree").remove("copies").apply();
    for (int i = 0; i < 5; i++) {
      File f = new File(getFilesDir(), i + ".png");
      if (tmp[i] != null)
        java.nio.file.Files.move(
            tmp[i].toPath(), f.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
      else f.delete();
    }
    Mascot.invalidate();
    Reminder.clearPending(this);
    replace(settings, cfg);
    replace(data, notes);
    Reminder.restore(this);
  }
}

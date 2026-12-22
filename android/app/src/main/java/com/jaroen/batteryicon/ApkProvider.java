package com.jaroen.batteryicon;

import android.content.*;
import android.database.*;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;
import java.io.*;

public class ApkProvider extends ContentProvider {
  static final Uri APK = Uri.parse("content://com.jaroen.batteryicon.share/KomJiw.apk");

  public boolean onCreate() {
    return true;
  }

  public String getType(Uri u) {
    return "application/vnd.android.package-archive";
  }

  File apk(Uri u) {
    if (!APK.equals(u)) throw new IllegalArgumentException();
    return new File(getContext().getApplicationInfo().sourceDir);
  }

  public ParcelFileDescriptor openFile(Uri u, String mode) throws FileNotFoundException {
    if (!"r".equals(mode)) throw new FileNotFoundException();
    return ParcelFileDescriptor.open(apk(u), ParcelFileDescriptor.MODE_READ_ONLY);
  }

  public Cursor query(Uri u, String[] cols, String where, String[] args, String order) {
    File f = apk(u);
    if (cols == null) cols = new String[] {OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE};
    MatrixCursor c = new MatrixCursor(cols);
    MatrixCursor.RowBuilder r = c.newRow();
    for (String col : cols)
      r.add(
          OpenableColumns.SIZE.equals(col)
              ? Long.valueOf(f.length())
              : OpenableColumns.DISPLAY_NAME.equals(col) ? "KomJiw.apk" : null);
    return c;
  }

  public Uri insert(Uri u, ContentValues v) {
    throw new UnsupportedOperationException();
  }

  public int update(Uri u, ContentValues v, String s, String[] a) {
    throw new UnsupportedOperationException();
  }

  public int delete(Uri u, String s, String[] a) {
    throw new UnsupportedOperationException();
  }
}

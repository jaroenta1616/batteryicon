package com.jaroen.batteryicon;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;

final class Mascot {
  private static final Bitmap[] cache = new Bitmap[5];

  private Mascot() {}

  static synchronized void invalidate() {
    java.util.Arrays.fill(cache, null);
  }

  // The dashboard, style picker, wheel and overlay all use the same pose and source.
  static synchronized Bitmap get(Context context, int pose) {
    if (cache[pose] != null) return cache[pose];
    String name = pose + ".png";
    File file = new File(context.getFilesDir(), name);
    Bitmap bitmap = null;
    if (file.isFile()) {
      BitmapFactory.Options options = new BitmapFactory.Options();
      options.inJustDecodeBounds = true;
      BitmapFactory.decodeFile(file.getPath(), options);
      options.inSampleSize = 1;
      while (Math.max(options.outWidth, options.outHeight) / options.inSampleSize > 1024)
        options.inSampleSize *= 2;
      options.inJustDecodeBounds = false;
      bitmap = BitmapFactory.decodeFile(file.getPath(), options);
    }
    if (bitmap == null) {
      try (InputStream stream = context.getAssets().open("mascot/" + name)) {
        bitmap = BitmapFactory.decodeStream(stream);
      } catch (IOException error) {
        throw new IllegalStateException("Missing bundled pose " + name, error);
      }
    }
    if (bitmap != null) bitmap.setHasMipMap(true);
    cache[pose] = bitmap;
    return bitmap;
  }
}

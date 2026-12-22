package com.jaroen.batteryicon;

import android.content.*;
import android.os.*;
import android.provider.Settings;
import android.service.quicksettings.*;

public class LanternTile extends TileService {
  public void onStartListening() {
    super.onStartListening();
    refresh();
  }

  void refresh() {
    Tile t = getQsTile();
    if (t != null) {
      t.setLabel(Ui.t(this, "โคมไฟ", "Lantern"));
      t.setState(BatteryService.visible ? Tile.STATE_ACTIVE : Tile.STATE_INACTIVE);
      t.updateTile();
    }
  }

  public void onClick() {
    super.onClick();
    if (!Settings.canDrawOverlays(this)) return;
    try {
      startForegroundService(
          new Intent(this, BatteryService.class)
              .setAction(BatteryService.running ? "toggle" : "show"));
      new Handler(Looper.getMainLooper()).postDelayed(() -> refresh(), 500);
    } catch (Exception e) {
      android.widget.Toast.makeText(this, Ui.t(this, "เปิดแอปโคมไฟก่อน", "Open KomJiw first"), 0)
          .show();
    }
  }
}

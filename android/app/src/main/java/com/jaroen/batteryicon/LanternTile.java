package com.jaroen.batteryicon;
import android.service.quicksettings.*;import android.content.*;import android.provider.Settings;import android.os.*;
public class LanternTile extends TileService {
public void onStartListening(){super.onStartListening();refresh();}
void refresh(){Tile t=getQsTile();if(t!=null){t.setLabel("โคมไฟ");t.setState(BatteryService.visible?Tile.STATE_ACTIVE:Tile.STATE_INACTIVE);t.updateTile();}}
public void onClick(){super.onClick();if(!Settings.canDrawOverlays(this))return;try{startForegroundService(new Intent(this,BatteryService.class).setAction(BatteryService.running?"toggle":"show"));new Handler(Looper.getMainLooper()).postDelayed(()->refresh(),500);}catch(Exception e){android.widget.Toast.makeText(this,"เปิดแอปโคมไฟก่อน",0).show();}}
}

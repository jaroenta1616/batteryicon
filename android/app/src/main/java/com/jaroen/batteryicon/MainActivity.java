package com.jaroen.batteryicon;
import android.app.*;import android.os.*;import android.content.*;import android.net.Uri;import android.provider.Settings;import android.widget.*;
public class MainActivity extends Activity {
LinearLayout l; android.content.SharedPreferences prefs;
void button(String title,Runnable r){Button b=new Button(this);b.setText(title);l.addView(b);b.setOnClickListener(v->r.run());}
void slider(String title,String key,int min,int max,int def){TextView t=new TextView(this);l.addView(t);SeekBar b=new SeekBar(this);b.setMax(max-min);b.setProgress(prefs.getInt(key,def)-min);t.setText(title+" "+(b.getProgress()+min));l.addView(b);b.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar s,int p,boolean u){t.setText(title+" "+(p+min));prefs.edit().putInt(key,p+min).apply();}public void onStartTrackingTouch(SeekBar s){}public void onStopTrackingTouch(SeekBar s){}});}
public void onCreate(Bundle b){super.onCreate(b);prefs=getSharedPreferences("lantern",0);ScrollView sc=new ScrollView(this);l=new LinearLayout(this);l.setOrientation(1);l.setPadding(32,48,32,32);sc.addView(l);setContentView(sc);
TextView t=new TextView(this);t.setText("Lantern Battery v0.5\nโคมไฟแบตเตอรี่");t.setTextSize(24);l.addView(t);
button("อนุญาตแสดงทับแอปอื่น",()->startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,Uri.parse("package:"+getPackageName()))));
if(Build.VERSION.SDK_INT>=33)button("อนุญาตการแจ้งเตือน",()->startActivity(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE,getPackageName())));
if(Build.VERSION.SDK_INT>=33)button("เพิ่มปุ่มโคมไฟในแผงตั้งค่าด่วน",()->getSystemService(StatusBarManager.class).requestAddTileService(new ComponentName(this,LanternTile.class),"โคมไฟ",android.graphics.drawable.Icon.createWithResource(this,android.R.drawable.ic_lock_idle_charging),getMainExecutor(),result->Toast.makeText(this,"หากไม่พบปุ่ม ให้แก้ไขแผงตั้งค่าด่วน",0).show()));
slider("ขนาด (%)","size",50,120,80);slider("ระยะจากขอบขวา","offset",3,120,3);
Switch sw=new Switch(this);sw.setText("โคมแกว่งเบา ๆ");sw.setChecked(prefs.getBoolean("swing",false));l.addView(sw);sw.setOnCheckedChangeListener((v,c)->prefs.edit().putBoolean("swing",c).apply());
button("แสดงโคม / ใช้การตั้งค่า",()->{if(Settings.canDrawOverlays(this))startForegroundService(new Intent(this,BatteryService.class));else Toast.makeText(this,"กรุณาอนุญาตก่อน",0).show();});
button("ซ่อน / แสดง",()->{if(Settings.canDrawOverlays(this))startForegroundService(new Intent(this,BatteryService.class).setAction("toggle"));});
button("ปิดการทำงานทั้งหมด",()->stopService(new Intent(this,BatteryService.class)));
TextView hint=new TextView(this);hint.setText("แตะโคมหนึ่งครั้งเพื่อซ่อน แล้วเปิดกลับจากแถบแจ้งเตือน หรือหน้านี้");l.addView(hint);}
}

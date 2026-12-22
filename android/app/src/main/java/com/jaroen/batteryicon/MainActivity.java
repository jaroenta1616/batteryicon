package com.jaroen.batteryicon;
import android.app.*;import android.os.*;import android.content.*;import android.net.Uri;import android.provider.Settings;import android.widget.*;
public class MainActivity extends Activity {
LinearLayout l; android.content.SharedPreferences prefs;
void button(String title,Runnable r){Button b=new Button(this);b.setText(title);l.addView(b);b.setOnClickListener(v->r.run());}
void slider(String title,String key,int min,int max,int def){TextView t=new TextView(this);l.addView(t);SeekBar b=new SeekBar(this);b.setMax(max-min);b.setProgress(prefs.getInt(key,def)-min);t.setText(title+" "+(b.getProgress()+min));l.addView(b);b.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar s,int p,boolean u){t.setText(title+" "+(p+min));prefs.edit().putInt(key,p+min).apply();}public void onStartTrackingTouch(SeekBar s){}public void onStopTrackingTouch(SeekBar s){}});}
void option(String label,String key,boolean def){Switch s=new Switch(this);s.setText(label);s.setChecked(prefs.getBoolean(key,def));l.addView(s);s.setOnCheckedChangeListener((v,c)->prefs.edit().putBoolean(key,c).apply());}
protected void onActivityResult(int r,int c,Intent data){super.onActivityResult(r,c,data);if(r!=42||c!=RESULT_OK||data==null)return;try(java.util.zip.ZipInputStream z=new java.util.zip.ZipInputStream(getContentResolver().openInputStream(data.getData()))){java.util.zip.ZipEntry e;int count=0;while((e=z.getNextEntry())!=null){String n=e.getName();if(n.matches("[0-4]\\.png")){android.graphics.Bitmap b=android.graphics.BitmapFactory.decodeStream(z);if(b==null)throw new java.io.IOException();try(java.io.FileOutputStream o=openFileOutput(n,MODE_PRIVATE)){b.compress(android.graphics.Bitmap.CompressFormat.PNG,100,o);}count++;}z.closeEntry();}Toast.makeText(this,"นำเข้าภาพ "+count+" รูป",1).show();if(BatteryService.running){stopService(new Intent(this,BatteryService.class));startForegroundService(new Intent(this,BatteryService.class));}}catch(Exception e){Toast.makeText(this,"นำเข้าไม่สำเร็จ",1).show();}}
public void onCreate(Bundle b){super.onCreate(b);prefs=getSharedPreferences("lantern",0);ScrollView sc=new ScrollView(this);l=new LinearLayout(this);l.setOrientation(1);l.setPadding(32,48,32,32);sc.addView(l);setContentView(sc);
TextView t=new TextView(this);t.setText("Lantern Battery v0.6\nโคมไฟแบตเตอรี่");t.setTextSize(24);l.addView(t);
button("อนุญาตแสดงทับแอปอื่น",()->startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,Uri.parse("package:"+getPackageName()))));
if(Build.VERSION.SDK_INT>=33)button("อนุญาตการแจ้งเตือน",()->startActivity(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE,getPackageName())));
if(Build.VERSION.SDK_INT>=33)button("เพิ่มปุ่มโคมไฟในแผงตั้งค่าด่วน",()->getSystemService(StatusBarManager.class).requestAddTileService(new ComponentName(this,LanternTile.class),"โคมไฟ",android.graphics.drawable.Icon.createWithResource(this,android.R.drawable.ic_lock_idle_charging),getMainExecutor(),result->Toast.makeText(this,"หากไม่พบปุ่ม ให้แก้ไขแผงตั้งค่าด่วน",0).show()));
slider("ขนาด (%)","size",50,240,150);slider("ระยะจากขอบขวา","offset",3,120,3);
button("นำเข้าชุดภาพ HD (ZIP)",()->{Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("*/*");i.addCategory(Intent.CATEGORY_OPENABLE);startActivityForResult(i,42);});
button("อนุญาตเข้าถึงการแจ้งเตือน LINE / SMS",()->startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)));
option("แสดงเฉพาะเมื่อมีแจ้งเตือน","eventOnly",false);option("LINE","line",true);option("SMS","sms",true);option("Messenger","messenger",false);
Switch sw=new Switch(this);sw.setText("โคมแกว่งเบา ๆ");sw.setChecked(prefs.getBoolean("swing",false));l.addView(sw);sw.setOnCheckedChangeListener((v,c)->prefs.edit().putBoolean("swing",c).apply());
button("แสดงโคม / ใช้การตั้งค่า",()->{if(Settings.canDrawOverlays(this))startForegroundService(new Intent(this,BatteryService.class));else Toast.makeText(this,"กรุณาอนุญาตก่อน",0).show();});
button("ซ่อน / แสดง",()->{if(Settings.canDrawOverlays(this))startForegroundService(new Intent(this,BatteryService.class).setAction("toggle"));});
button("ปิดการทำงานทั้งหมด",()->stopService(new Intent(this,BatteryService.class)));
TextView hint=new TextView(this);hint.setText("แตะโคมหนึ่งครั้งเพื่อซ่อน แล้วเปิดกลับจากแถบแจ้งเตือน หรือหน้านี้");l.addView(hint);}
}

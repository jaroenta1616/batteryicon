package com.jaroen.batteryicon;
import android.app.*;import android.os.*;import android.content.*;import android.net.Uri;import android.provider.Settings;import android.widget.*;
public class MainActivity extends Activity {
public void onCreate(Bundle b){super.onCreate(b); LinearLayout l=new LinearLayout(this);l.setOrientation(1);l.setPadding(32,64,32,32);setContentView(l);
TextView t=new TextView(this);t.setText("Lantern Battery v0.2 — โคมไฟแบตเตอรี่");l.addView(t);
Button p=new Button(this);p.setText("1. อนุญาตแสดงทับแอปอื่น");l.addView(p);p.setOnClickListener(v->startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,Uri.parse("package:"+getPackageName()))));
Button s=new Button(this);s.setText("2. เปิดไอคอน");l.addView(s);s.setOnClickListener(v->{if(Settings.canDrawOverlays(this))startForegroundService(new Intent(this,BatteryService.class));else Toast.makeText(this,"กรุณาอนุญาตก่อน",0).show();});
Button x=new Button(this);x.setText("ปิดไอคอน");l.addView(x);x.setOnClickListener(v->stopService(new Intent(this,BatteryService.class)));}}

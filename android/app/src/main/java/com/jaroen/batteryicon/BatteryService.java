package com.jaroen.batteryicon;
import android.app.*;import android.os.*;import android.content.*;import android.graphics.*;import android.view.*;import android.provider.Settings;
public class BatteryService extends Service {
WindowManager wm; Lantern icon; boolean hidden=false; static volatile boolean visible=false,running=false; WindowManager.LayoutParams lp; boolean registered=false;
BroadcastReceiver receiver=new BroadcastReceiver(){public void onReceive(Context c,Intent i){int level=i.getIntExtra(BatteryManager.EXTRA_LEVEL,0),scale=i.getIntExtra(BatteryManager.EXTRA_SCALE,100);icon.percent=scale>0?Math.max(0,Math.min(100,100*level/scale)):0;int s=i.getIntExtra(BatteryManager.EXTRA_STATUS,0);icon.charging=s==BatteryManager.BATTERY_STATUS_CHARGING||s==BatteryManager.BATTERY_STATUS_FULL;icon.invalidate();}};
public IBinder onBind(Intent i){return null;}
int dp(float x){return Math.round(x*getResources().getDisplayMetrics().density);}
public void onCreate(){super.onCreate();running=true;NotificationManager nm=getSystemService(NotificationManager.class);nm.createNotificationChannel(new NotificationChannel("battery","Battery overlay",NotificationManager.IMPORTANCE_LOW));PendingIntent pi=PendingIntent.getActivity(this,0,new Intent(this,MainActivity.class),PendingIntent.FLAG_IMMUTABLE);startForeground(1,new Notification.Builder(this,"battery").setSmallIcon(android.R.drawable.ic_lock_idle_charging).setContentTitle("Lantern Battery").setContentText("Lantern active").setContentIntent(pi).build());
if(!Settings.canDrawOverlays(this)){stopSelf();return;}wm=getSystemService(WindowManager.class);icon=new Lantern(this);int size=getSharedPreferences("lantern",0).getInt("size",80);lp=new WindowManager.LayoutParams(dp(66*size/100f),dp(108*size/100f),WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,PixelFormat.TRANSLUCENT);lp.gravity=Gravity.TOP|Gravity.RIGHT;lp.x=dp(getSharedPreferences("lantern",0).getInt("offset",3));lp.y=0;icon.setOnClickListener(v->{hidden=true;icon.setVisibility(View.GONE);notifyState();});try{wm.addView(icon,lp);registerReceiver(receiver,new IntentFilter(Intent.ACTION_BATTERY_CHANGED));registered=true;notifyState();}catch(Exception e){stopSelf();}}
public int onStartCommand(Intent i,int flags,int id){if(i!=null&&"toggle".equals(i.getAction())&&icon!=null){hidden=!hidden;icon.setVisibility(hidden?View.GONE:View.VISIBLE);notifyState();}else if(icon!=null){hidden=false;icon.setVisibility(View.VISIBLE);int size=getSharedPreferences("lantern",0).getInt("size",80);lp.width=dp(66*size/100f);lp.height=dp(108*size/100f);lp.x=dp(getSharedPreferences("lantern",0).getInt("offset",3));if(icon.isAttachedToWindow())wm.updateViewLayout(icon,lp);notifyState();}return START_STICKY;}
void notifyState(){visible=!hidden;android.service.quicksettings.TileService.requestListeningState(this,new ComponentName(this,LanternTile.class));PendingIntent toggle=PendingIntent.getService(this,2,new Intent(this,BatteryService.class).setAction("toggle"),PendingIntent.FLAG_IMMUTABLE);PendingIntent open=PendingIntent.getActivity(this,0,new Intent(this,MainActivity.class),PendingIntent.FLAG_IMMUTABLE);getSystemService(NotificationManager.class).notify(1,new Notification.Builder(this,"battery").setSmallIcon(android.R.drawable.ic_lock_idle_charging).setContentTitle("Lantern Battery").setContentText(hidden?"แตะเพื่อแสดงโคมไฟ":"แตะเพื่อซ่อนโคมไฟ").setContentIntent(toggle).setOngoing(true).addAction(new Notification.Action.Builder(null,hidden?"แสดง":"ซ่อน",toggle).build()).addAction(new Notification.Action.Builder(null,"ตั้งค่า",open).build()).build());}
public void onDestroy(){running=false;visible=false;android.service.quicksettings.TileService.requestListeningState(this,new ComponentName(this,LanternTile.class));if(registered)unregisterReceiver(receiver);if(icon!=null&&icon.isAttachedToWindow())wm.removeView(icon);super.onDestroy();}
static class Lantern extends View {
int percent=0; boolean charging=false; Paint p=new Paint(3);
Lantern(Context c){super(c);}
void color(int c){p.setShader(null);p.setStyle(Paint.Style.FILL);p.setColor(c);}
void line(Canvas c,float x,float y,float xx,float yy,int col,float w){color(col);p.setStrokeWidth(w);p.setStrokeCap(Paint.Cap.ROUND);c.drawLine(x,y,xx,yy,p);}
protected void onDraw(Canvas c){super.onDraw(c);c.save();c.scale(getWidth()/66f,getHeight()/108f); if(getContext().getSharedPreferences("lantern",0).getBoolean("swing",false)){c.rotate((float)Math.sin(android.os.SystemClock.uptimeMillis()/850.0)*2,33,0);if(isShown())postInvalidateDelayed(100);}
int gold=0xffe9b85c, dark=0xff85501e;
line(c,33,0,33,18,dark,2);line(c,32,0,32,18,gold,0.8f);
int bright=Color.rgb(155+percent,32+percent/3,36+percent/5);
if(charging){color(0x33ffbc45);c.drawOval(2,15,64,82,p);}
color(0xff781725);p.setShader(new RadialGradient(27,39,34,new int[]{bright,0xffad2032,0xff681322},null,Shader.TileMode.CLAMP));c.drawOval(5,20,61,78,p);p.setShader(null);
color(gold);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(.85f);c.drawOval(5,20,61,78,p);
for(int w=12;w<=44;w+=16){p.setColor(0x99ffcf78);c.drawOval(33-w/2f,20,33+w/2f,78,p);}
color(dark);c.drawRoundRect(19,16,47,24,3,3,p);c.drawRoundRect(20,74,46,81,3,3,p);
color(gold);c.drawRoundRect(20,16,46,20,2,2,p);c.drawRoundRect(21,76,45,79,2,2,p);
color(0xff821b29);c.drawRoundRect(10,38,56,61,9,9,p);
color(gold);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(.7f);c.drawRoundRect(10,38,56,61,9,9,p);
color(0xfffff0bb);p.setTypeface(Typeface.create("sans-serif-medium",Typeface.BOLD));p.setTextSize(16);p.setTextAlign(Paint.Align.CENTER);c.drawText(percent+"%",33,55,p);
line(c,33,81,33,88,gold,1.6f);color(gold);c.drawCircle(33,89,3,p);for(int i=-3;i<=3;i++)line(c,33+i*.8f,91,33+i*1.6f,103, i%2==0?gold:0xffc44b32,1.1f);
if(charging){color(0xffffe49a);p.setTextSize(10);c.drawText("⚡",33,35,p);}c.restore();}
}
}

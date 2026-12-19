package com.bechir.connect;
import android.app.*;
import android.content.*;
import android.content.pm.ServiceInfo;
import android.os.*;

/** Visible, user-initiated local transfer session. No restart after process death. */
public final class TransferSessionService extends Service {
 static final String STOP="com.bechir.connect.STOP_TRANSFER";
 private static final String CHANNEL="local_transfer";
 @Override public IBinder onBind(Intent i){return null;}
 @Override public int onStartCommand(Intent i,int flags,int id){
  if(i==null){stopSelf();return START_NOT_STICKY;}
  boolean fr=i.getBooleanExtra("fr",false);
  NotificationManager nm=getSystemService(NotificationManager.class);
  nm.createNotificationChannel(new NotificationChannel(CHANNEL,fr?"Transfert local":"نقل الملفات",NotificationManager.IMPORTANCE_LOW));
  Intent open=new Intent(this,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);
  Intent stop=new Intent(this,MainActivity.class).setAction(STOP).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);
  PendingIntent returnTo=PendingIntent.getActivity(this,1,open,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
  PendingIntent end=PendingIntent.getActivity(this,2,stop,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
  Notification n=new Notification.Builder(this,CHANNEL).setSmallIcon(android.R.drawable.stat_sys_upload)
   .setContentTitle("BECHIR CONNECT").setContentText(fr?"Session locale active":"جلسة نقل محلية نشطة")
   .setContentIntent(returnTo).addAction(new Notification.Action.Builder(null,fr?"Arrêter":"إيقاف",end).build())
   .setVisibility(Notification.VISIBILITY_PRIVATE).setOngoing(true).setOnlyAlertOnce(true).build();
  startForeground(80,n,ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC);
  return START_NOT_STICKY;
 }
 @Override public void onDestroy(){stopForeground(STOP_FOREGROUND_REMOVE);super.onDestroy();}
}

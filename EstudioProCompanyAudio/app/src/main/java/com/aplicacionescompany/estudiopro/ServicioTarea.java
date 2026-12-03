package com.aplicacionescompany.estudiopro;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.PendingIntent;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.IBinder;

/** Aviso persistente mientras una tarea larga de la app sigue trabajando. */
public final class ServicioTarea extends Service {
    private static final String CHANNEL="estudio_tareas";
    private static final String A_INICIAR="com.aplicacionescompany.estudiopro.TASK_START";
    private static final String A_AVANCE="com.aplicacionescompany.estudiopro.TASK_PROGRESS";
    private static final String A_TERMINAR="com.aplicacionescompany.estudiopro.TASK_STOP";
    private static final String A_CANCELAR="com.aplicacionescompany.estudiopro.TASK_CANCEL";
    private static volatile boolean cancelacionSolicitada=false;
    static boolean cancelacionSolicitada(){return cancelacionSolicitada;}
    static void solicitarCancelacion(){cancelacionSolicitada=true;}
    private static final String EXTRA_TITULO="titulo",EXTRA_DETALLE="detalle",EXTRA_PCT="pct";
    private static final int ID=7402;
    static void iniciar(Context c,String titulo,String detalle){cancelacionSolicitada=false;Intent i=new Intent(c,ServicioTarea.class);i.setAction(A_INICIAR);i.putExtra(EXTRA_TITULO,titulo);i.putExtra(EXTRA_DETALLE,detalle);if(Build.VERSION.SDK_INT>=26)c.startForegroundService(i);else c.startService(i);}
    static void avance(Context c,int pct){Intent i=new Intent(c,ServicioTarea.class);i.setAction(A_AVANCE);i.putExtra(EXTRA_PCT,pct);try{c.startService(i);}catch(Exception ignored){}}
    static void terminar(Context c){Intent i=new Intent(c,ServicioTarea.class);i.setAction(A_TERMINAR);try{c.startService(i);}catch(Exception ignored){}}
    private String titulo="Tarea en curso",detalle="Estudio Pro Company está trabajando.",canal;
    @Override public void onCreate(){super.onCreate();canal=getString(android.R.string.untitled);if(Build.VERSION.SDK_INT>=26){NotificationChannel ch=new NotificationChannel(CHANNEL,"Tareas de Estudio Pro Company",NotificationManager.IMPORTANCE_LOW);ch.setDescription("Avance de conversiones y procesos largos");((NotificationManager)getSystemService(NOTIFICATION_SERVICE)).createNotificationChannel(ch);}}
    @Override public int onStartCommand(Intent i,int flags,int startId){if(i==null){stopSelf(startId);return START_NOT_STICKY;}String a=i.getAction();if(A_CANCELAR.equals(a)){cancelacionSolicitada=true;return START_NOT_STICKY;}if(A_TERMINAR.equals(a)){cancelacionSolicitada=false;stopForeground(true);stopSelf(startId);return START_NOT_STICKY;}if(A_INICIAR.equals(a)){titulo=i.getStringExtra(EXTRA_TITULO);detalle=i.getStringExtra(EXTRA_DETALLE);startForeground(ID,notificacion(0));}else if(A_AVANCE.equals(a)){((NotificationManager)getSystemService(NOTIFICATION_SERVICE)).notify(ID,notificacion(i.getIntExtra(EXTRA_PCT,0)));}return START_NOT_STICKY;}
    private Notification notificacion(int p){Notification.Builder b=Build.VERSION.SDK_INT>=26?new Notification.Builder(this,CHANNEL):new Notification.Builder(this);b.setSmallIcon(android.R.drawable.stat_sys_upload).setContentTitle(titulo).setContentText((cancelacionSolicitada?"Cancelando… ":"")+detalle+" Avance: "+p+"%.").setOngoing(true).setOnlyAlertOnce(true).setProgress(100,Math.max(0,Math.min(100,p)),false);Intent action=new Intent(this,ServicioTarea.class);action.setAction(A_CANCELAR);int flags=PendingIntent.FLAG_UPDATE_CURRENT|(Build.VERSION.SDK_INT>=23?PendingIntent.FLAG_IMMUTABLE:0);PendingIntent pi=PendingIntent.getService(this,ID,action,flags);b.addAction(android.R.drawable.ic_menu_close_clear_cancel,"Cancelar",pi);return b.build();}
    @Override public IBinder onBind(Intent i){return null;}
}

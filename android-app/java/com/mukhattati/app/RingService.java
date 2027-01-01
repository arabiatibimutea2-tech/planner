package com.mukhattati.app;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ServiceInfo;
import android.content.res.AssetFileDescriptor;
import android.media.AudioAttributes;
import android.media.AudioDeviceInfo;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.util.Log;
import androidx.core.app.NotificationCompat;
import androidx.core.app.ServiceCompat;
import androidx.core.content.ContextCompat;

/** A real alarm: starts softly, grows loud within seconds, and goes on for a minute and a half unless it is stopped. */
public class RingService extends Service {
    static final String STOP = "com.mukhattati.app.RING_STOP";
    private static final String CH = "ring_v1";
    private static final int ID = 900010, LONG = 90000;
    private static volatile boolean ringing;
    private final Handler h = new Handler(Looper.getMainLooper());
    private MediaPlayer player;
    private PowerManager.WakeLock awake;
    private String title = "", body = "";
    private long since;

    static boolean on() { return ringing; }
    static void start(Context c, String title, String body) { ContextCompat.startForegroundService(c, new Intent(c, RingService.class).putExtra("title", title).putExtra("body", body)); }
    static void stop(Context c) { if (ringing) try { c.startService(new Intent(c, RingService.class).setAction(STOP)); } catch (RuntimeException e) { c.stopService(new Intent(c, RingService.class)); } }

    private static void channel(Context c) {
        if (Build.VERSION.SDK_INT < 26) return;
        NotificationChannel n = new NotificationChannel(CH, "المنبه", NotificationManager.IMPORTANCE_HIGH); n.setSound(null, null); n.enableVibration(false); n.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        c.getSystemService(NotificationManager.class).createNotificationChannel(n);
    }

    private static NotificationCompat.Builder note(Context c, String title, String body) {
        channel(c); int f = PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE;
        return new NotificationCompat.Builder(c, CH).setSmallIcon(android.R.drawable.ic_lock_idle_alarm).setContentTitle(title).setContentText(body).setCategory(NotificationCompat.CATEGORY_ALARM).setPriority(NotificationCompat.PRIORITY_MAX).setVisibility(NotificationCompat.VISIBILITY_PUBLIC).setAutoCancel(true)
            .setContentIntent(PendingIntent.getActivity(c, 73, new Intent(c, MainActivity.class).setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP), f));
    }

    /** If Android lets no service start, at least the notification is there. */
    static void plain(Context c, String title, String body) { try { c.getSystemService(NotificationManager.class).notify(ID + 1, note(c, title, body).build()); } catch (RuntimeException e) { Log.w("Ring", e); } }

    @Override public IBinder onBind(Intent in) { return null; }

    @Override public int onStartCommand(Intent in, int flags, int id) {
        if (in == null) { stopSelf(); return START_NOT_STICKY; }
        if (STOP.equals(in.getAction())) { end(false); return START_NOT_STICKY; }
        String t = in.getStringExtra("title"), b = in.getStringExtra("body");
        if (t != null && !t.isEmpty()) { title = t; body = b == null ? "" : b; }
        PendingIntent off = PendingIntent.getService(this, 74, new Intent(this, RingService.class).setAction(STOP), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification n = note(this, title.isEmpty() ? "منبه مخططي" : title, body).setOngoing(true).setAutoCancel(false).addAction(0, "إيقاف المنبه", off).setDeleteIntent(off).build();
        ServiceCompat.startForeground(this, ID, n, Build.VERSION.SDK_INT >= 29 ? ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK : 0);
        since = System.currentTimeMillis();
        if (!ringing) { ringing = true; begin(); }
        h.removeCallbacks(over); h.postDelayed(over, LONG);
        return START_NOT_STICKY;
    }

    private final Runnable over = () -> end(true);
    private final Runnable grow = new Runnable() { @Override public void run() { float v = Math.min(1f, .25f + (System.currentTimeMillis() - since) / 5000f); MediaPlayer p = player; if (p == null) return; p.setVolume(v, v); if (v < 1f) h.postDelayed(this, 300); } };

    private SharedPreferences box() { return getSharedPreferences("alarms", MODE_PRIVATE); }

    private void begin() {
        awake = ((PowerManager) getSystemService(POWER_SERVICE)).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "mukhattati:ring"); awake.acquire(LONG + 5000);
        AudioManager am = (AudioManager) getSystemService(AUDIO_SERVICE); int mode = am.getMode(); boolean call = mode == AudioManager.MODE_IN_CALL || mode == AudioManager.MODE_IN_COMMUNICATION;
        AudioAttributes aa = new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build();
        if (!call) try { // no noise into a phone call: it only vibrates then
            loud(am); player = new MediaPlayer(); player.setAudioAttributes(aa);
            try (AssetFileDescriptor f = getResources().openRawResourceFd(R.raw.alarm)) { player.setDataSource(f.getFileDescriptor(), f.getStartOffset(), f.getLength()); }
            player.setLooping(true); player.prepare(); player.setVolume(.25f, .25f); player.start(); h.post(grow);
        } catch (Exception e) { Log.w("Ring", e); }
        long[] beat = { 0, 700, 400 }; Vibrator v = (Vibrator) getSystemService(VIBRATOR_SERVICE);
        try { if (v != null && v.hasVibrator()) { if (Build.VERSION.SDK_INT >= 26) v.vibrate(VibrationEffect.createWaveform(beat, 0), aa); else v.vibrate(beat, 0); } } catch (RuntimeException e) { Log.w("Ring", e); }
    }

    /** Full alarm volume while it rings, except into earphones. The person's own level comes back afterwards. */
    private void loud(AudioManager am) {
        for (AudioDeviceInfo d : am.getDevices(AudioManager.GET_DEVICES_OUTPUTS)) switch (d.getType()) {
            case AudioDeviceInfo.TYPE_WIRED_HEADSET: case AudioDeviceInfo.TYPE_WIRED_HEADPHONES: case AudioDeviceInfo.TYPE_BLUETOOTH_A2DP: case AudioDeviceInfo.TYPE_BLUETOOTH_SCO: case AudioDeviceInfo.TYPE_USB_HEADSET: case AudioDeviceInfo.TYPE_HEARING_AID: case 26: return;
            default: }
        try { int was = am.getStreamVolume(AudioManager.STREAM_ALARM), max = am.getStreamMaxVolume(AudioManager.STREAM_ALARM); if (was >= max) return;
            if (!box().contains("vol")) box().edit().putInt("vol", was).commit(); am.setStreamVolume(AudioManager.STREAM_ALARM, max, 0); } catch (RuntimeException e) { Log.w("Ring", e); }
    }

    private void quiet() {
        h.removeCallbacksAndMessages(null);
        if (player != null) { try { player.stop(); } catch (RuntimeException e) { Log.w("Ring", e); } player.release(); player = null; }
        try { ((Vibrator) getSystemService(VIBRATOR_SERVICE)).cancel(); } catch (RuntimeException e) { Log.w("Ring", e); }
        int was = box().getInt("vol", -1); if (was >= 0) { try { ((AudioManager) getSystemService(AUDIO_SERVICE)).setStreamVolume(AudioManager.STREAM_ALARM, was, 0); } catch (RuntimeException e) { Log.w("Ring", e); } box().edit().remove("vol").commit(); }
        if (awake != null && awake.isHeld()) awake.release();
    }

    private void end(boolean alone) {
        boolean was = ringing; ringing = false; quiet(); ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE);
        if (alone && !title.isEmpty()) plain(this, title, body); // nobody was there: leave word of it
        if (was) { FocusService.close(); if (!alone) PlannerPlugin.tell("ringoff"); } stopSelf();
    }

    @Override public void onDestroy() { if (ringing) { ringing = false; quiet(); } super.onDestroy(); }
}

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
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.media.AudioManager;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.provider.Settings;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import androidx.core.app.NotificationCompat;
import androidx.core.app.ServiceCompat;
import androidx.core.content.ContextCompat;

/** The focus capsule over the whole phone. Calls come through by themselves, and «ضروري» always opens the phone. */
public class FocusService extends Service {
    private static final String CH = "focus_v1", BACK = "com.mukhattati.app.FOCUS_BACK";
    private static final int ID = 900020, AWAY = 5 * 60000, AFTER = 95000;
    private static FocusService live;
    private final Handler h = new Handler(Looper.getMainLooper());
    private WindowManager wm;
    private LinearLayout root;
    private TextView head, clock, task, small;
    private ProgressBar bar;
    private LinearLayout buttons;
    private long end, total, away;
    private String text = "";
    private boolean done, asking;

    private static SharedPreferences box(Context c) { return c.getSharedPreferences("focus", MODE_PRIVATE); }
    static boolean allowed(Context c) { return Settings.canDrawOverlays(c); }
    static boolean on() { return live != null; }

    static void start(Context c, long end, long total, String text) {
        SharedPreferences b = box(c); boolean same = live != null && b.getLong("end", 0) == end;
        b.edit().putLong("end", end).putLong("total", total).putString("text", text).putLong("away", same ? b.getLong("away", 0) : 0).commit();
        ContextCompat.startForegroundService(c, new Intent(c, FocusService.class));
    }
    static void off(Context c) { box(c).edit().clear().commit(); FocusService s = live; if (s != null) s.h.post(s::quit); }
    static void finished() { FocusService s = live; if (s != null) s.h.post(s::tick); }
    /** The alarm was stopped or is over: a finished capsule leaves the screen. */
    static void close() { FocusService s = live; if (s != null) s.h.post(() -> { if (s.done) s.quit(); }); }

    @Override public IBinder onBind(Intent in) { return null; }
    @Override public void onCreate() { super.onCreate(); live = this; wm = (WindowManager) getSystemService(WINDOW_SERVICE); }

    @Override public int onStartCommand(Intent in, int flags, int id) {
        SharedPreferences b = box(this); end = b.getLong("end", 0); total = Math.max(1, b.getLong("total", 1)); text = b.getString("text", ""); away = b.getLong("away", 0);
        if (in != null && BACK.equals(in.getAction())) leave(0);
        done = false; try { note(); } catch (RuntimeException e) { Log.w("FocusLock", e); stopSelf(); return START_NOT_STICKY; }
        if (end <= System.currentTimeMillis() || !allowed(this)) { quit(); return START_NOT_STICKY; }
        h.removeCallbacksAndMessages(null); show(false); tick(); return START_STICKY;
    }

    private void note() {
        if (Build.VERSION.SDK_INT >= 26) { NotificationChannel n = new NotificationChannel(CH, "قفل التركيز", NotificationManager.IMPORTANCE_LOW); n.setSound(null, null); getSystemService(NotificationManager.class).createNotificationChannel(n); }
        boolean out = away > System.currentTimeMillis(); int f = PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE;
        NotificationCompat.Builder b = new NotificationCompat.Builder(this, CH).setSmallIcon(android.R.drawable.ic_lock_idle_lock).setOngoing(true).setContentTitle(out ? "وقت ضروري" : "قفل التركيز شغّال").setContentText(out ? "شاشة التركيز ترجع بعد ٥ دقائق" : text);
        if (out) b.addAction(0, "ارجعي للتركيز", PendingIntent.getService(this, 75, new Intent(this, FocusService.class).setAction(BACK), f));
        ServiceCompat.startForeground(this, ID, b.build(), Build.VERSION.SDK_INT >= 34 ? ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE : 0);
    }

    private void leave(long until) { away = until; asking = false; box(this).edit().putLong("away", until).commit(); }

    private boolean calling() {
        int m = ((AudioManager) getSystemService(AUDIO_SERVICE)).getMode();
        return m == AudioManager.MODE_RINGTONE || m == AudioManager.MODE_IN_CALL || m == AudioManager.MODE_IN_COMMUNICATION || m == AudioManager.MODE_CALL_SCREENING;
    }

    private void tick() {
        h.removeCallbacks(next); long now = System.currentTimeMillis();
        if (now >= end + AFTER) { quit(); return; }
        if (now >= end && !done) { done = true; asking = false; if (away > now) { quit(); return; } paint(); }
        if (!calling() && away > 0 && away <= now) { leave(0); note(); }
        boolean want = !calling() && away <= now; if (want) { show(true); draw(); } else hide();
        h.postDelayed(next, 1000 - now % 1000);
    }
    private final Runnable next = this::tick;

    private void show(boolean add) {
        if (root == null) build();
        if (!add || root.getParent() != null) return;
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT, Build.VERSION.SDK_INT >= 26 ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY : WindowManager.LayoutParams.TYPE_PHONE,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS, PixelFormat.OPAQUE);
        p.setTitle("FocusLock"); if (Build.VERSION.SDK_INT >= 28) p.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        try { asking = false; paint(); draw(); wm.addView(root, p); } catch (RuntimeException e) { Log.w("FocusLock", e); quit(); }
    }
    private void hide() { if (root != null && root.getParent() != null) try { wm.removeViewImmediate(root); } catch (RuntimeException e) { Log.w("FocusLock", e); } }
    private void quit() { h.removeCallbacksAndMessages(null); hide(); box(this).edit().clear().commit(); ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE); stopSelf(); if (live == this) live = null; }
    @Override public void onDestroy() { h.removeCallbacksAndMessages(null); hide(); if (live == this) live = null; super.onDestroy(); }

    private int dp(float v) { return Math.round(v * getResources().getDisplayMetrics().density); }
    private static String ar(String s) { StringBuilder b = new StringBuilder(); for (char c : s.toCharArray()) b.append(c >= '0' && c <= '9' ? (char) ('٠' + c - '0') : c); return b.toString(); }
    private TextView line(float size, int color, boolean bold, int top) {
        TextView t = new TextView(this); t.setTextSize(size); t.setTextColor(color); t.setGravity(Gravity.CENTER); if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2); p.topMargin = dp(top); root.addView(t, p); return t;
    }
    private void build() {
        root = new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL); root.setGravity(Gravity.CENTER); root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL); root.setPadding(dp(28), dp(48), dp(28), dp(48)); root.setClickable(true);
        root.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[] { Color.parseColor("#2B2440"), Color.parseColor("#1B3A2F") }));
        head = line(20, Color.parseColor("#D9CFF0"), false, 0); clock = line(68, Color.WHITE, true, 6); clock.setTextDirection(View.TEXT_DIRECTION_LTR);
        bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal); bar.setMax(1000); bar.setProgressTintList(android.content.res.ColorStateList.valueOf(Color.parseColor("#F08A74"))); bar.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.parseColor("#66FFFFFF")));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, dp(10)); p.topMargin = dp(14); root.addView(bar, p);
        task = line(22, Color.WHITE, true, 22); task.setMaxLines(3); task.setEllipsize(android.text.TextUtils.TruncateAt.END); small = line(15, Color.parseColor("#C9D8CF"), false, 10);
        buttons = new LinearLayout(this); buttons.setOrientation(LinearLayout.VERTICAL); p = new LinearLayout.LayoutParams(-1, -2); p.topMargin = dp(44); root.addView(buttons, p); paint();
    }
    private void button(String tag, String label, String color, int ink, Runnable on) {
        Button b = new Button(this); b.setText(label); b.setTextSize(18); b.setTextColor(ink); b.setAllCaps(false); b.setStateListAnimator(null); GradientDrawable g = new GradientDrawable(); g.setColor(Color.parseColor(color)); g.setCornerRadius(dp(28)); b.setBackground(g);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, dp(56)); p.topMargin = dp(10); b.setOnClickListener(v -> on.run()); buttons.addView(b, p);
        b.post(() -> { int[] at = new int[2]; b.getLocationOnScreen(at); Log.i("FocusLock", "button " + tag + " " + (at[0] + b.getWidth() / 2) + " " + (at[1] + b.getHeight() / 2)); });
    }
    private void paint() {
        if (root == null) return; buttons.removeAllViews();
        if (done) { button("stop", "إيقاف المنبه", "#F08A74", Color.BLACK, () -> { RingService.stop(this); quit(); }); }
        else if (!asking) button("need", "ضروري", "#40FFFFFF", Color.WHITE, () -> { asking = true; paint(); draw(); });
        else {
            button("call", "📞 مكالمة ضرورية", "#4CAF7A", Color.BLACK, () -> { out(); try { startActivity(new Intent(Intent.ACTION_DIAL).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); } catch (RuntimeException e) { Log.w("FocusLock", e); } });
            button("five", "🆘 شيء طارئ (٥ دقائق)", "#F2C14E", Color.BLACK, this::out);
            button("end", "فك القفل لين تخلص الكبسولة", "#33FFFFFF", Color.WHITE, this::quit);
            button("back", "أرجع أركّز", "#00FFFFFF", Color.WHITE, () -> { asking = false; paint(); draw(); });
        }
    }
    private void out() { leave(System.currentTimeMillis() + AWAY); paint(); hide(); note(); tick(); }
    private void draw() {
        long left = Math.max(0, end - System.currentTimeMillis()), s = (left + 999) / 1000;
        head.setText(done ? "انتهت الكبسولة. أحسنتِ!" : asking ? "إيش الضروري؟" : "وقت التركيز"); clock.setText(ar(String.format(java.util.Locale.US, "%d:%02d", s / 60, s % 60)));
        bar.setProgress((int) Math.min(1000, 1000 - left * 1000 / total)); task.setText(text); small.setText(done ? "" : "المكالمات توصلك عادي");
    }
}

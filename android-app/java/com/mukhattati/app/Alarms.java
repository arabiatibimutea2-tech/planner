package com.mukhattati.app;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;
import org.json.JSONArray;
import org.json.JSONObject;

/** The planner's own alarms. They ring by RingService, not as a short notification sound. */
public class Alarms extends BroadcastReceiver {
    private static final String FIRE = "com.mukhattati.app.ALARM";
    private static final long LATE = 10 * 60000L;

    private static SharedPreferences box(Context c) { return c.getSharedPreferences("alarms", Context.MODE_PRIVATE); }
    private static JSONArray list(Context c, String k) { try { return new JSONArray(box(c).getString(k, "[]")); } catch (Exception e) { return new JSONArray(); } }
    static String all(Context c) { JSONArray r = list(c, "list"), cap = list(c, "cap"); for (int i = 0; i < cap.length(); i++) r.put(cap.opt(i)); return r.toString(); }

    /** which: "list" for reminders, "cap" for the end of the focus capsule. */
    static void set(Context c, String which, String json) throws Exception {
        new JSONArray(json); box(c).edit().putString("cap".equals(which) ? "cap" : "list", json).commit(); next(c);
    }

    private static synchronized void next(Context c) {
        long now = System.currentTimeMillis(), from = Math.max(box(c).getLong("fired", 0), now - LATE), at = Long.MAX_VALUE;
        for (String k : new String[] { "list", "cap" }) { JSONArray l = list(c, k); for (int i = 0; i < l.length(); i++) { JSONObject o = l.optJSONObject(i); long t = o == null ? 0 : o.optLong("at"); if (t > from && t < at) at = t; } }
        AlarmManager m = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        PendingIntent p = PendingIntent.getBroadcast(c, 71, new Intent(c, Alarms.class).setAction(FIRE), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        if (at == Long.MAX_VALUE) { m.cancel(p); return; }
        PendingIntent show = PendingIntent.getActivity(c, 72, new Intent(c, MainActivity.class), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        try { m.setAlarmClock(new AlarmManager.AlarmClockInfo(at, show), p); } catch (SecurityException e) { m.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, p); }
    }

    @Override public void onReceive(Context c, Intent in) {
        if (FIRE.equals(in.getAction())) {
            long now = System.currentTimeMillis() + 1500, from = Math.max(box(c).getLong("fired", 0), now - LATE); StringBuilder title = new StringBuilder(); String body = ""; int n = 0; boolean cap = false;
            for (String k : new String[] { "cap", "list" }) { JSONArray l = list(c, k); for (int i = 0; i < l.length(); i++) {
                JSONObject o = l.optJSONObject(i); long t = o == null ? 0 : o.optLong("at"); if (t <= from || t > now) continue;
                if (n++ > 0) title.append("، "); title.append(o.optString("title")); if (n == 1) body = o.optString("body"); if (k.equals("cap")) cap = true; } }
            box(c).edit().putLong("fired", now).commit();
            if (n > 0) { if (cap) FocusService.finished(); try { RingService.start(c, title.toString(), n == 1 ? body : ""); } catch (RuntimeException e) { RingService.plain(c, title.toString(), body); } PlannerPlugin.tell("ring"); }
        }
        next(c);
    }
}

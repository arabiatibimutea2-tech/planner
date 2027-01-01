package com.mukhattati.app;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.view.View;
import android.widget.RemoteViews;
import org.json.JSONArray;
import org.json.JSONObject;

public class TasksWidget extends AppWidgetProvider {
    static final String TICK = "com.mukhattati.app.TICK", ROW = "com.mukhattati.app.ROW";

    static int[] ids(Context c) { return AppWidgetManager.getInstance(c).getAppWidgetIds(new ComponentName(c, TasksWidget.class)); }

    static void refresh(Context c) {
        AppWidgetManager m = AppWidgetManager.getInstance(c); int[] all = ids(c);
        if (all.length == 0) return;
        for (int id : all) m.updateAppWidget(id, view(c, id));
        m.notifyAppWidgetViewDataChanged(all, R.id.w_list);
        PendingIntent next = PendingIntent.getBroadcast(c, 1, new Intent(c, TasksWidget.class).setAction(TICK), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        AlarmManager am = c.getSystemService(AlarmManager.class);
        if (am != null) am.set(AlarmManager.RTC, Store.nextBorder(), next);
    }

    private static RemoteViews view(Context c, int id) {
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_tasks);
        JSONObject days = Store.snap(c).optJSONObject("days"), day = days == null ? null : days.optJSONObject(Store.today());
        int all = 0, done = 0;
        if (day != null) {
            JSONArray ps = day.optJSONArray("p");
            for (int i = 0; ps != null && i < ps.length(); i++) {
                JSONArray items = ps.optJSONObject(i).optJSONArray("i");
                for (int j = 0; j < items.length(); j++) { all++; if (items.optJSONObject(j).optInt("d") == 1) done++; }
            }
        }
        JSONObject top = Store.snap(c).optJSONObject("top"); String motto = top == null ? "" : top.optString("m"); int high = AppWidgetManager.getInstance(c).getAppWidgetOptions(id).getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 999);
        v.setViewVisibility(R.id.w_hero, motto.isEmpty() || (high > 0 && high < 190) ? View.GONE : View.VISIBLE); v.setTextViewText(R.id.w_motto, motto);
        android.graphics.Bitmap girl = top == null ? null : Store.icon(Store.icons(c), top.optString("c")); if (girl != null) v.setImageViewBitmap(R.id.w_girl, girl); v.setViewVisibility(R.id.w_girl, girl == null ? View.GONE : View.VISIBLE);
        v.setTextViewText(R.id.w_day, day == null ? "مهام اليوم" : day.optString("l"));
        v.setTextViewText(R.id.w_count, all == 0 ? "" : Store.ar(done) + " من " + Store.ar(all));
        v.setProgressBar(R.id.w_bar, Math.max(1, all), done, false);
        v.setViewVisibility(R.id.w_bar, all == 0 ? View.INVISIBLE : View.VISIBLE);
        v.setTextViewText(R.id.w_empty, day == null ? "افتحي مخططي لتظهر مهامك هنا" : all > 0 ? "أنجزتِ مهام اليوم كلها ✓" : "ما في مهام اليوم");
        v.setEmptyView(R.id.w_list, R.id.w_empty);
        v.setRemoteAdapter(R.id.w_list, new Intent(c, WidgetList.class).setData(Uri.parse("planner://list/" + id)));
        int mutable = Build.VERSION.SDK_INT >= 31 ? PendingIntent.FLAG_MUTABLE : 0;
        v.setPendingIntentTemplate(R.id.w_list, PendingIntent.getBroadcast(c, 2, new Intent(c, TasksWidget.class).setAction(ROW), PendingIntent.FLAG_UPDATE_CURRENT | mutable));
        Intent open = new Intent(c, MainActivity.class).putExtra("go", "todo").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        PendingIntent app = PendingIntent.getActivity(c, 3, open, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        v.setOnClickPendingIntent(R.id.w_head, app); v.setOnClickPendingIntent(R.id.w_hero, app); v.setOnClickPendingIntent(R.id.w_empty, app);
        Intent add = new Intent(c, QuickAdd.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        v.setOnClickPendingIntent(R.id.w_add, PendingIntent.getActivity(c, 4, add, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
        return v;
    }

    @Override public void onAppWidgetOptionsChanged(Context c, AppWidgetManager m, int id, android.os.Bundle o) { refresh(c); }

    @Override public void onUpdate(Context c, AppWidgetManager m, int[] some) { refresh(c); }

    @Override
    public void onReceive(Context c, Intent in) {
        String a = in.getAction();
        if (TICK.equals(a) || Intent.ACTION_MY_PACKAGE_REPLACED.equals(a)) { refresh(c); return; }
        if (ROW.equals(a)) {
            String item = in.getStringExtra("i"), day = in.getStringExtra("day"); if (item == null || day == null) return;
            try { Store.add(c, new JSONObject().put("t", "set").put("day", day).put("i", item).put("v", in.getIntExtra("v", 1))); } catch (Exception e) { return; }
            Store.last(c, day, in.getIntExtra("v", 1) == 1 ? item : "");
            refresh(c); SectionWidget.refresh(c); PlannerPlugin.ping(); return;
        }
        super.onReceive(c, in);
    }
}

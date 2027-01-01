package com.mukhattati.app;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.widget.RemoteViews;
import org.json.JSONArray;
import org.json.JSONObject;

/** One section of the planner as coloured cards. Each placed widget remembers its own section. */
public class SectionWidget extends AppWidgetProvider {
    static final String ROW = "com.mukhattati.app.SECTION_ROW", PLACED = "com.mukhattati.app.SECTION_PLACED";
    private static final int MUTABLE = PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 31 ? PendingIntent.FLAG_MUTABLE : 0), FIXED = PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE;

    static JSONObject info(Context c, String sec) { JSONObject secs = Store.snap(c).optJSONObject("secs"); return secs == null ? null : secs.optJSONObject(sec); }

    static boolean pin(Context c, AppWidgetManager m, String sec) {
        JSONObject info = info(c, sec); RemoteViews look = new RemoteViews(c.getPackageName(), R.layout.widget_section_preview); if (info != null) look.setTextViewText(R.id.w_title, info.optString("n"));
        Bundle b = new Bundle(); b.putParcelable(AppWidgetManager.EXTRA_APPWIDGET_PREVIEW, look);
        c.getSharedPreferences("sections", 0).edit().putString("next", sec).putLong("nextAt", System.currentTimeMillis()).commit();
        PendingIntent placed = PendingIntent.getBroadcast(c, 0, new Intent(c, SectionWidget.class).setAction(PLACED).setData(Uri.parse("planner://placed/" + sec)).putExtra("sec", sec), MUTABLE);
        return m.requestPinAppWidget(new ComponentName(c, SectionWidget.class), b, placed);
    }

    static void refresh(Context c) {
        AppWidgetManager m = AppWidgetManager.getInstance(c); int[] all = m.getAppWidgetIds(new ComponentName(c, SectionWidget.class));
        for (int id : all) m.updateAppWidget(id, view(c, id));
        if (all.length > 0) m.notifyAppWidgetViewDataChanged(all, R.id.w_list);
    }

    private static RemoteViews view(Context c, int id) {
        String sec = Store.section(c, id); JSONObject info = info(c, sec); RemoteViews v = new RemoteViews(c.getPackageName(), info != null && info.optInt("g") == 1 ? R.layout.widget_section_grid : R.layout.widget_section); int left = 0;
        JSONArray rows = info == null ? new JSONArray() : info.optJSONArray("r"); for (int i = 0; i < rows.length(); i++) if (rows.optJSONObject(i).optInt("d") == 0 && !rows.optJSONObject(i).has("cal")) left++;
        v.setTextViewText(R.id.w_title, sec.isEmpty() ? "مخططي" : info == null ? "" : info.optString("n"));
        if (info != null && !info.optString("h").isEmpty()) SectionList.tint(c, v, R.id.w_title, SectionList.hue(info.optString("h")));
        android.graphics.Bitmap face = info == null ? null : Store.icon(Store.icons(c), info.optString("c")); if (face != null) v.setImageViewBitmap(R.id.w_face, face); v.setViewVisibility(R.id.w_face, face == null ? View.GONE : View.VISIBLE);
        v.setTextViewText(R.id.w_count, left == 0 || info == null || info.optInt("one") == 1 ? "" : Store.ar(left));
        v.setTextViewText(R.id.w_empty, sec.isEmpty() ? "اضغطي هنا لاختيار القسم" : info == null ? "افتحي مخططي ليظهر القسم هنا" : info.optString("z"));
        v.setEmptyView(R.id.w_list, R.id.w_empty);
        v.setRemoteAdapter(R.id.w_list, new Intent(c, SectionList.class).setData(Uri.parse("planner://section/" + id + "/" + sec + (info != null && info.optInt("g") == 1 ? "/g" : ""))).putExtra("sec", sec).putExtra("id", id));
        Intent open = new Intent(c, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).setData(Uri.parse("planner://open/" + id));
        v.setPendingIntentTemplate(R.id.w_list, info != null && info.optInt("tick") == 1 ? PendingIntent.getBroadcast(c, 0, new Intent(c, SectionWidget.class).setAction(ROW).setData(Uri.parse("planner://row/" + sec)).putExtra("sec", sec), MUTABLE) : PendingIntent.getActivity(c, 0, open, MUTABLE));
        PendingIntent app = sec.isEmpty() ? PendingIntent.getActivity(c, 0, new Intent(c, ChooseSection.class).setData(Uri.parse("planner://choose/" + id)).putExtra("id", id).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK), FIXED)
            : PendingIntent.getActivity(c, 0, new Intent(open).setData(Uri.parse("planner://head/" + id + "/" + sec)).putExtra("go", "sec:" + sec), FIXED);
        v.setOnClickPendingIntent(R.id.w_head, app); v.setOnClickPendingIntent(R.id.w_empty, app);
        boolean add = info != null && !info.optString("a").isEmpty(); v.setViewVisibility(R.id.w_add, add ? View.VISIBLE : View.GONE);
        if (add) {
            v.setContentDescription(R.id.w_add, info.optString("a"));
            v.setOnClickPendingIntent(R.id.w_add, PendingIntent.getActivity(c, 0, new Intent(c, QuickAdd.class).setData(Uri.parse("planner://add/" + sec)).putExtra("sec", sec).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK), FIXED));
        }
        return v;
    }

    @Override
    public void onUpdate(Context c, AppWidgetManager m, int[] some) {
        SharedPreferences p = c.getSharedPreferences("sections", 0);
        for (int id : some) if (Store.section(c, id).isEmpty() && System.currentTimeMillis() - p.getLong("nextAt", 0) < 180000) { Store.section(c, id, p.getString("next", "")); p.edit().remove("nextAt").commit(); }
        refresh(c);
    }

    /** How many cards fit side by side. */
    static int columns(Context c, int id) { int w = AppWidgetManager.getInstance(c).getAppWidgetOptions(id).getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0); return w <= 0 ? 2 : w < 200 ? 1 : w < 430 ? 2 : 3; }

    @Override public void onAppWidgetOptionsChanged(Context c, AppWidgetManager m, int id, Bundle o) { refresh(c); }

    @Override public void onDeleted(Context c, int[] gone) { SharedPreferences.Editor e = c.getSharedPreferences("sections", 0).edit(); for (int id : gone) e.remove("w" + id); e.apply(); }

    @Override
    public void onReceive(Context c, Intent in) {
        String a = in.getAction(), sec = in.getStringExtra("sec");
        if (Intent.ACTION_MY_PACKAGE_REPLACED.equals(a)) refresh(c);
        else if (PLACED.equals(a)) { int id = in.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, 0); if (id != 0 && sec != null) { Store.section(c, id, sec); refresh(c); } }
        else if (ROW.equals(a)) {
            String row = in.getStringExtra("row"); if (row == null || sec == null) return;
            try {
                JSONObject r = new JSONObject(row); int v = in.getIntExtra("v", 1);
                Store.add(c, new JSONObject().put("t", "set").put("day", r.optString("day", Store.today())).put("i", r.getString("i")).put("v", v)); Store.lastRow(c, sec, v == 1 ? r : null);
            } catch (Exception e) { return; }
            refresh(c); TasksWidget.refresh(c); PlannerPlugin.ping();
        } else super.onReceive(c, in);
    }
}

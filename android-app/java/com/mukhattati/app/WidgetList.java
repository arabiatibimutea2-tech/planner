package com.mukhattati.app;

import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Paint;
import android.util.Base64;
import android.view.View;
import android.widget.RemoteViews;
import android.widget.RemoteViewsService;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.json.JSONArray;
import org.json.JSONObject;

public class WidgetList extends RemoteViewsService {
    @Override public RemoteViewsFactory onGetViewFactory(Intent in) { return new Rows(getApplicationContext()); }

    static class Rows implements RemoteViewsFactory {
        final Context c; List<JSONObject> rows = new ArrayList<>(); Map<String, Bitmap> pics = new HashMap<>(); String day = "";
        Rows(Context c) { this.c = c; }
        @Override public void onCreate() {}
        @Override public void onDestroy() {}

        /** The period of now comes first, then what follows it, then the earlier ones. */
        @Override
        public void onDataSetChanged() {
            List<JSONObject> out = new ArrayList<>(); Map<String, Bitmap> got = new HashMap<>(); String today = Store.today();
            try {
                JSONObject d = Store.snap(c).getJSONObject("days").getJSONObject(today), icons = Store.icons(c);
                JSONArray ps = d.getJSONArray("p"); int now = Store.period(), n = ps.length(); String last = Store.last(c, today); JSONObject undo = null;
                for (int q = 0; q < n; q++) {
                    int at = (now + q) % n; JSONObject p = ps.getJSONObject(at); JSONArray items = p.getJSONArray("i");
                    int left = 0; for (int j = 0; j < items.length(); j++) { if (items.getJSONObject(j).optInt("d") == 0) left++; else if (items.getJSONObject(j).getString("i").equals(last)) undo = items.getJSONObject(j); }
                    if (left == 0) continue; // finished items leave the widget
                    out.add(new JSONObject().put("head", p.getString("n")).put("now", q == 0).put("left", left).put("i", "head:" + p.getString("k")));
                    for (int j = 0; j < items.length(); j++) {
                        JSONObject it = items.getJSONObject(j); if (it.optInt("d") == 1) continue; out.add(it); String key = it.optString("c");
                        if (!key.isEmpty() && !got.containsKey(key) && icons.has(key)) {
                            byte[] b = Base64.decode(icons.getString(key), Base64.DEFAULT); Bitmap m = BitmapFactory.decodeByteArray(b, 0, b.length); if (m != null) got.put(key, m);
                        }
                    }
                }
                if (undo != null && !out.isEmpty()) out.add(new JSONObject().put("undo", undo.getString("x")).put("i", last).put("d", 1));
            } catch (Exception e) { /* nothing saved for today: the empty text shows */ }
            rows = out; pics = got; day = today;
        }

        @Override
        public RemoteViews getViewAt(int at) {
            if (at < 0 || at >= rows.size()) return getLoadingView();
            JSONObject r = rows.get(at);
            if (r.has("head")) {
                RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_head); int left = r.optInt("left"); boolean now = r.optBoolean("now");
                v.setTextViewText(R.id.h_name, r.optString("head") + (now ? " · الآن" : ""));
                ink(v, R.id.h_name, now ? R.color.w_accent : R.color.w_muted);
                v.setTextViewText(R.id.h_left, "باقي " + Store.ar(left));
                return v;
            }
            if (r.has("undo")) {
                RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_undo);
                v.setTextViewText(R.id.u_text, "↩ تراجع عن «" + r.optString("undo") + "»");
                v.setOnClickFillInIntent(R.id.u_text, new Intent().putExtra("i", r.optString("i")).putExtra("day", day).putExtra("v", 0));
                return v;
            }
            RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_row); boolean done = r.optInt("d") == 1; String sub = r.optString("s"), emo = r.optString("e");
            v.setTextViewText(R.id.r_text, r.optString("x")); ink(v, R.id.r_text, done ? R.color.w_muted : R.color.w_ink);
            v.setInt(R.id.r_text, "setPaintFlags", Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG | (done ? Paint.STRIKE_THRU_TEXT_FLAG : 0));
            v.setTextViewText(R.id.r_sub, sub); v.setViewVisibility(R.id.r_sub, sub.isEmpty() ? View.GONE : View.VISIBLE);
            v.setImageViewResource(R.id.r_chk, done ? R.drawable.w_check_on : R.drawable.w_check_off);
            v.setContentDescription(R.id.r_chk, done ? "منجزة" : "غير منجزة");
            Bitmap pic = pics.get(r.optString("c"));
            if (pic != null) v.setImageViewBitmap(R.id.r_pic, pic);
            v.setViewVisibility(R.id.r_pic, pic != null ? View.VISIBLE : View.GONE);
            v.setTextViewText(R.id.r_emo, emo); v.setViewVisibility(R.id.r_emo, pic == null && !emo.isEmpty() ? View.VISIBLE : View.GONE);
            v.setOnClickFillInIntent(R.id.r_row, new Intent().putExtra("i", r.optString("i")).putExtra("day", day).putExtra("v", done ? 0 : 1));
            return v;
        }

        /** By name where Android can, so the text follows light and dark at once. */
        private void ink(RemoteViews v, int id, int color) { if (android.os.Build.VERSION.SDK_INT >= 31) v.setColor(id, "setTextColor", color); else v.setTextColor(id, c.getColor(color)); }

        @Override public int getCount() { return rows.size(); }
        @Override public RemoteViews getLoadingView() { return new RemoteViews(c.getPackageName(), R.layout.widget_loading); }
        @Override public int getViewTypeCount() { return 4; }
        @Override public long getItemId(int at) { return at < rows.size() ? (rows.get(at).has("undo") ? "undo" : rows.get(at).optString("i")).hashCode() : at; }
        @Override public boolean hasStableIds() { return true; }
    }
}

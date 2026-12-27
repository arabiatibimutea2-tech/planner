package com.mukhattati.app;

import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.util.Base64;
import android.view.View;
import android.widget.RemoteViews;
import android.widget.RemoteViewsService;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;

public class SectionList extends RemoteViewsService {
    @Override public RemoteViewsFactory onGetViewFactory(Intent in) { return new Rows(getApplicationContext(), in.getStringExtra("sec")); }

    static int note(String hue) {
        switch (hue) {
            case "green": return R.drawable.note_green;
            case "terracotta": return R.drawable.note_terracotta;
            case "magenta": return R.drawable.note_magenta;
            case "violet": return R.drawable.note_violet;
            case "teal": return R.drawable.note_teal;
            case "orange": return R.drawable.note_orange;
            case "blue": return R.drawable.note_blue;
            case "rose": return R.drawable.note_rose;
            case "olive": return R.drawable.note_olive;
            default: return R.drawable.note_gold;
        }
    }

    static class Rows implements RemoteViewsFactory {
        final Context c; final String sec; List<JSONObject> rows = new ArrayList<>(); JSONObject pics = new JSONObject(); boolean tick = false;
        Rows(Context c, String sec) { this.c = c; this.sec = sec == null ? "" : sec; }
        @Override public void onCreate() {}
        @Override public void onDestroy() {}

        @Override
        public void onDataSetChanged() {
            List<JSONObject> out = new ArrayList<>(); JSONObject info = SectionWidget.info(c, sec); pics = Store.icons(c); tick = info != null && info.optInt("tick") == 1;
            JSONArray r = info == null ? new JSONArray() : info.optJSONArray("r"); boolean keep = info != null && info.optInt("keep") == 1;
            for (int i = 0; i < r.length(); i++) if (keep || r.optJSONObject(i).optInt("d") == 0) out.add(r.optJSONObject(i));
            JSONObject last = tick && !keep ? Store.lastRow(c, sec) : null;
            if (last != null) try { out.add(new JSONObject().put("undo", last)); } catch (Exception e) { /* only the undo row is lost */ }
            rows = out;
        }

        private Bitmap pic(JSONObject r, String k) {
            String key = r.optString(k); if (key.isEmpty() || !pics.has(key)) return null;
            try { byte[] b = Base64.decode(pics.optString(key), Base64.DEFAULT); return BitmapFactory.decodeByteArray(b, 0, b.length); } catch (Exception e) { return null; }
        }

        @Override
        public RemoteViews getViewAt(int at) {
            if (at < 0 || at >= rows.size()) return getLoadingView();
            JSONObject r = rows.get(at), last = r.optJSONObject("undo");
            if (last != null) {
                RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_undo); v.setTextViewText(R.id.u_text, "↩ تراجع عن «" + last.optString("x") + "»");
                v.setOnClickFillInIntent(R.id.u_text, new Intent().putExtra("row", last.toString()).putExtra("v", 0)); return v;
            }
            RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_note); String x = r.optString("x"), s = r.optString("s"), emo = r.optString("e"); Bitmap ink = pic(r, "k"), face = pic(r, "c"); boolean done = r.optInt("d") == 1;
            if (x.isEmpty() && ink == null) x = "بخط اليد";
            v.setInt(R.id.n_note, "setBackgroundResource", note(r.optString("h")));
            v.setTextViewText(R.id.n_text, x); v.setViewVisibility(R.id.n_text, x.isEmpty() ? View.GONE : View.VISIBLE);
            v.setTextViewText(R.id.n_sub, s); v.setViewVisibility(R.id.n_sub, s.isEmpty() ? View.GONE : View.VISIBLE);
            v.setViewVisibility(R.id.n_chk, tick ? View.VISIBLE : View.GONE);
            v.setImageViewResource(R.id.n_chk, done ? R.drawable.w_check_on : R.drawable.w_check_off); v.setContentDescription(R.id.n_chk, done ? "منجزة" : "غير منجزة");
            if (face != null) v.setImageViewBitmap(R.id.n_pic, face); v.setViewVisibility(R.id.n_pic, face != null ? View.VISIBLE : View.GONE);
            v.setTextViewText(R.id.n_emo, emo); v.setViewVisibility(R.id.n_emo, face == null && !emo.isEmpty() ? View.VISIBLE : View.GONE);
            if (ink != null) v.setImageViewBitmap(R.id.n_ink, ink); v.setViewVisibility(R.id.n_ink, ink != null ? View.VISIBLE : View.GONE);
            v.setOnClickFillInIntent(R.id.n_note, tick ? new Intent().putExtra("row", r.toString()).putExtra("v", done ? 0 : 1) : new Intent().putExtra("go", "sec:" + sec + ":" + r.optString("i")));
            return v;
        }

        @Override public int getCount() { return rows.size(); }
        @Override public RemoteViews getLoadingView() { return new RemoteViews(c.getPackageName(), R.layout.widget_loading); }
        @Override public int getViewTypeCount() { return 3; }
        @Override public long getItemId(int at) { return at < rows.size() ? (rows.get(at).optString("i", "undo") + rows.get(at).optString("day")).hashCode() : at; }
        @Override public boolean hasStableIds() { return true; }
    }
}

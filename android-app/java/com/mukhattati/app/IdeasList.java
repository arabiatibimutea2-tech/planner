package com.mukhattati.app;

import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.util.Base64;
import android.view.View;
import android.widget.RemoteViews;
import android.widget.RemoteViewsService;
import org.json.JSONArray;
import org.json.JSONObject;

public class IdeasList extends RemoteViewsService {
    @Override public RemoteViewsFactory onGetViewFactory(Intent in) { return new Rows(getApplicationContext()); }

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
        final Context c; JSONArray rows = new JSONArray(); JSONObject pics = new JSONObject();
        Rows(Context c) { this.c = c; }
        @Override public void onCreate() {}
        @Override public void onDestroy() {}
        @Override public void onDataSetChanged() { JSONArray a = Store.snap(c).optJSONArray("ideas"); rows = a == null ? new JSONArray() : a; pics = Store.icons(c); }

        @Override
        public RemoteViews getViewAt(int at) {
            JSONObject r = rows.optJSONObject(at); if (r == null) return getLoadingView();
            RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_note); String x = r.optString("x"), key = r.optString("c"); Bitmap ink = null;
            if (!key.isEmpty() && pics.has(key)) try { byte[] b = Base64.decode(pics.optString(key), Base64.DEFAULT); ink = BitmapFactory.decodeByteArray(b, 0, b.length); } catch (Exception e) { /* the text alone */ }
            if (x.isEmpty() && ink == null) x = "فكرة بخط اليد";
            v.setInt(R.id.n_note, "setBackgroundResource", note(r.optString("h")));
            v.setTextViewText(R.id.n_text, x); v.setViewVisibility(R.id.n_text, x.isEmpty() ? View.GONE : View.VISIBLE);
            if (ink != null) v.setImageViewBitmap(R.id.n_ink, ink);
            v.setViewVisibility(R.id.n_ink, ink != null ? View.VISIBLE : View.GONE);
            v.setOnClickFillInIntent(R.id.n_note, new Intent().putExtra("go", "ideas:" + r.optString("i")));
            return v;
        }

        @Override public int getCount() { return rows.length(); }
        @Override public RemoteViews getLoadingView() { return new RemoteViews(c.getPackageName(), R.layout.widget_loading); }
        @Override public int getViewTypeCount() { return 2; }
        @Override public long getItemId(int at) { JSONObject r = rows.optJSONObject(at); return r == null ? at : r.optString("i").hashCode(); }
        @Override public boolean hasStableIds() { return true; }
    }
}

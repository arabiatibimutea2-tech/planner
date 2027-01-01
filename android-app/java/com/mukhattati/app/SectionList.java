package com.mukhattati.app;

import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.view.View;
import android.widget.RemoteViews;
import android.widget.RemoteViewsService;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;

public class SectionList extends RemoteViewsService {
    @Override public RemoteViewsFactory onGetViewFactory(Intent in) { return new Rows(getApplicationContext(), in.getStringExtra("sec"), in.getIntExtra("id", 0)); }

    private static final int[] SLOT = { R.id.slot1, R.id.slot2, R.id.slot3 };
    private static final int[] NOTE = { R.id.n_note1, R.id.n_note2, R.id.n_note3 };
    private static final int[] PIC = { R.id.n_pic1, R.id.n_pic2, R.id.n_pic3 };
    private static final int[] EMO = { R.id.n_emo1, R.id.n_emo2, R.id.n_emo3 };
    private static final int[] INK = { R.id.n_ink1, R.id.n_ink2, R.id.n_ink3 };
    private static final int[] TEXT = { R.id.n_text1, R.id.n_text2, R.id.n_text3 };
    private static final int[] SUB = { R.id.n_sub1, R.id.n_sub2, R.id.n_sub3 };
    private static final int[] BAR = { R.id.n_bar1, R.id.n_bar2, R.id.n_bar3 };
    private static final int[] TAPE = { R.id.n_tape1, R.id.n_tape2, R.id.n_tape3 };
    private static final int[] CHK = { R.id.n_chk1, R.id.n_chk2, R.id.n_chk3 };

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

    static int hue(String h) {
        switch (h) {
            case "green": return R.color.h_green;
            case "terracotta": return R.color.h_terracotta;
            case "magenta": return R.color.h_magenta;
            case "violet": return R.color.h_violet;
            case "teal": return R.color.h_teal;
            case "orange": return R.color.h_orange;
            case "blue": return R.color.h_blue;
            case "rose": return R.color.h_rose;
            case "olive": return R.color.h_olive;
            default: return R.color.h_gold;
        }
    }
    static void tint(Context c, RemoteViews v, int id, int color) { if (android.os.Build.VERSION.SDK_INT >= 31) v.setColor(id, "setTextColor", color); else v.setTextColor(id, c.getColor(color)); }

    static class Rows implements RemoteViewsFactory {
        final Context c; final String sec; final int id; int cols = 1; List<JSONObject> rows = new ArrayList<>(); JSONObject pics = new JSONObject(); boolean tick = false, grid = false;
        Rows(Context c, String sec, int id) { this.c = c; this.id = id; this.sec = sec == null ? "" : sec; }
        @Override public void onCreate() {}
        @Override public void onDestroy() {}

        @Override
        public void onDataSetChanged() {
            List<JSONObject> out = new ArrayList<>(); JSONObject info = SectionWidget.info(c, sec); pics = Store.icons(c); tick = info != null && info.optInt("tick") == 1; grid = info != null && info.optInt("g") == 1; cols = grid ? SectionWidget.columns(c, id) : 1;
            JSONArray r = info == null ? new JSONArray() : info.optJSONArray("r"); boolean keep = info != null && info.optInt("keep") == 1;
            for (int i = 0; i < r.length(); i++) if (keep || r.optJSONObject(i).has("cal") || r.optJSONObject(i).optInt("d") == 0) out.add(r.optJSONObject(i));
            JSONObject last = tick && !keep ? Store.lastRow(c, sec) : null;
            if (last != null) try { out.add(new JSONObject().put("undo", last)); } catch (Exception e) { /* only the undo row is lost */ }
            rows = out;
        }

        private Bitmap pic(JSONObject r, String k) { return Store.icon(pics, r.optString(k)); }

        /** One line of the list: two or three cards beside each other. */
        private RemoteViews cards(int line) {
            RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_cards);
            for (int k = 0; k < SLOT.length; k++) {
                int at = line * cols + k; if (k >= cols) { v.setViewVisibility(SLOT[k], View.GONE); continue; }
                if (at >= rows.size()) { v.setViewVisibility(SLOT[k], View.INVISIBLE); continue; }
                v.setViewVisibility(SLOT[k], View.VISIBLE); JSONObject r = rows.get(at), last = r.optJSONObject("undo"); boolean undo = last != null, done = r.optInt("d") == 1;
                String x = undo ? "↩ تراجع عن «" + last.optString("x") + "»" : r.optString("x"), s = r.optString("s"), emo = r.optString("e"); Bitmap ink = pic(r, "k"), face = pic(r, "c"); if (x.isEmpty() && ink == null) x = "بخط اليد";
                v.setInt(NOTE[k], "setBackgroundResource", undo ? R.drawable.w_hero : note(r.optString("h"))); v.setViewVisibility(TAPE[k], undo ? View.INVISIBLE : View.VISIBLE);
                if (android.os.Build.VERSION.SDK_INT >= 31) v.setColor(TAPE[k], "setColorFilter", hue(r.optString("h"))); else v.setInt(TAPE[k], "setColorFilter", c.getColor(hue(r.optString("h"))));
                v.setTextViewText(TEXT[k], x); v.setViewVisibility(TEXT[k], x.isEmpty() ? View.GONE : View.VISIBLE); v.setInt(TEXT[k], "setMaxLines", face != null || !emo.isEmpty() || ink != null ? 2 : 5);
                v.setTextViewText(SUB[k], s); v.setViewVisibility(SUB[k], s.isEmpty() ? View.GONE : View.VISIBLE);
                v.setViewVisibility(CHK[k], tick && !undo ? View.VISIBLE : View.GONE); v.setImageViewResource(CHK[k], done ? R.drawable.w_check_on : R.drawable.w_check_off); v.setContentDescription(CHK[k], done ? "منجزة" : "غير منجزة");
                if (face != null) v.setImageViewBitmap(PIC[k], face); v.setViewVisibility(PIC[k], face != null ? View.VISIBLE : View.GONE);
                v.setTextViewText(EMO[k], emo); v.setViewVisibility(EMO[k], face == null && !emo.isEmpty() ? View.VISIBLE : View.GONE);
                if (ink != null) v.setImageViewBitmap(INK[k], ink); v.setViewVisibility(INK[k], ink != null ? View.VISIBLE : View.GONE);
                v.setViewVisibility(BAR[k], r.has("p") ? View.VISIBLE : View.GONE); v.setProgressBar(BAR[k], 100, r.optInt("p"), false);
                v.setOnClickFillInIntent(NOTE[k], undo ? new Intent().putExtra("row", last.toString()).putExtra("v", 0) : tick ? new Intent().putExtra("row", r.toString()).putExtra("v", done ? 0 : 1) : new Intent().putExtra("go", "sec:" + sec + ":" + r.optString("i")));
            }
            return v;
        }

        @Override
        public RemoteViews getViewAt(int at) {
            if (at < 0 || at >= getCount()) return getLoadingView();
            if (grid) return cards(at);
            JSONObject r = rows.get(at), last = r.optJSONObject("undo");
            if (last != null) {
                RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_undo); v.setTextViewText(R.id.u_text, "↩ تراجع عن «" + last.optString("x") + "»");
                v.setOnClickFillInIntent(R.id.u_text, new Intent().putExtra("row", last.toString()).putExtra("v", 0)); return v;
            }
            if (r.has("cal")) { RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_cal); Bitmap m = pic(r, "k"); if (m != null) v.setImageViewBitmap(R.id.c_month, m); return v; }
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

        @Override public int getCount() { return (rows.size() + cols - 1) / cols; }
        @Override public RemoteViews getLoadingView() { return new RemoteViews(c.getPackageName(), R.layout.widget_loading); }
        @Override public int getViewTypeCount() { return 6; }
        @Override public long getItemId(int n) { int at = n * cols; return at < rows.size() ? (rows.get(at).optString("i", "undo") + rows.get(at).optString("day")).hashCode() : at; }
        @Override public boolean hasStableIds() { return true; }
    }
}

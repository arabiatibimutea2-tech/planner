package com.mukhattati.app;

import android.content.Context;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.Calendar;
import java.util.Iterator;
import java.util.Locale;
import org.json.JSONArray;
import org.json.JSONObject;

/** What the widget shows (snap.json, made by the planner page) and what was done in the widget (ops.json, waiting for the page). */
final class Store {
    private Store() {}

    static File dir(Context c) { File d = new File(c.getFilesDir(), "widget"); d.mkdirs(); return d; }

    static byte[] bytes(InputStream in) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream(); byte[] b = new byte[16384]; int n;
        while ((n = in.read(b)) > 0) out.write(b, 0, n);
        return out.toByteArray();
    }

    private static String read(Context c, String name) {
        try (InputStream in = new FileInputStream(new File(dir(c), name))) { return new String(bytes(in), "UTF-8"); } catch (Exception e) { return null; }
    }

    private static void write(Context c, String name, String text) throws Exception {
        File t = new File(dir(c), name + ".tmp");
        try (FileOutputStream o = new FileOutputStream(t)) { o.write(text.getBytes("UTF-8")); o.getFD().sync(); }
        if (!t.renameTo(new File(dir(c), name))) throw new Exception("rename " + name);
    }

    static synchronized JSONObject snap(Context c) { try { return new JSONObject(read(c, "snap.json")); } catch (Exception e) { return new JSONObject(); } }

    static synchronized JSONObject icons(Context c) { try { return new JSONObject(read(c, "icons.json")); } catch (Exception e) { return new JSONObject(); } }

    static android.graphics.Bitmap icon(JSONObject icons, String key) {
        if (key == null || key.isEmpty() || !icons.has(key)) return null;
        try { byte[] b = android.util.Base64.decode(icons.optString(key), android.util.Base64.DEFAULT); return android.graphics.BitmapFactory.decodeByteArray(b, 0, b.length); } catch (Exception e) { return null; }
    }

    static synchronized JSONArray ops(Context c) { try { return new JSONArray(read(c, "ops.json")); } catch (Exception e) { return new JSONArray(); } }

    /** The page's newest state. What was tapped and is not yet in the page stays on top of it. */
    static synchronized void save(Context c, String snap, String icons) throws Exception {
        JSONObject s = new JSONObject(snap); JSONArray waiting = ops(c);
        for (int i = 0; i < waiting.length(); i++) apply(s, waiting.getJSONObject(i));
        if (icons != null) write(c, "icons.json", icons);
        write(c, "snap.json", s.toString());
    }

    static synchronized void add(Context c, JSONObject op) throws Exception {
        JSONArray a = ops(c); JSONObject s = snap(c);
        long n = System.currentTimeMillis();
        if (a.length() > 0) n = Math.max(n, a.getJSONObject(a.length() - 1).getLong("n") + 1);
        op.put("n", n); a.put(op); apply(s, op);
        write(c, "ops.json", a.toString()); write(c, "snap.json", s.toString());
    }

    /** The item that was finished last in the widget, so that one tap can bring it back. */
    static synchronized void last(Context c, String day, String item) { try { write(c, "last.json", new JSONObject().put("day", day).put("i", item).toString()); } catch (Exception e) { /* only the undo row is lost */ } }

    static synchronized String last(Context c, String day) {
        try { JSONObject o = new JSONObject(read(c, "last.json")); return day.equals(o.getString("day")) ? o.getString("i") : ""; } catch (Exception e) { return ""; }
    }

    static synchronized void done(Context c, long upTo) throws Exception {
        JSONArray a = ops(c), keep = new JSONArray();
        for (int i = 0; i < a.length(); i++) if (a.getJSONObject(i).getLong("n") > upTo) keep.put(a.getJSONObject(i));
        write(c, "ops.json", keep.toString());
    }

    private static void apply(JSONObject s, JSONObject op) throws Exception {
        String t = op.getString("t"), on = op.getString("day"); JSONObject days = s.optJSONObject("days"), secs = s.optJSONObject("secs"), day = days == null ? null : days.optJSONObject(on);
        if ("new".equals(t)) { // the newest entry stands first, as in the planner
            JSONObject sec = secs == null ? null : secs.optJSONObject(op.getString("sec")); if (sec == null) return;
            JSONArray old = sec.getJSONArray("r"), all = new JSONArray(); String id = op.getString("id");
            all.put(new JSONObject().put("i", sec.optString("k") + id).put("x", op.getString("x")).put("h", "gold"));
            for (int i = 0; i < old.length(); i++) { if (old.getJSONObject(i).getString("i").endsWith(id)) return; all.put(old.getJSONObject(i)); }
            sec.put("r", all); return;
        }
        JSONArray ps = day == null ? new JSONArray() : day.getJSONArray("p");
        for (int i = 0; i < ps.length(); i++) {
            JSONObject p = ps.getJSONObject(i); JSONArray items = p.getJSONArray("i");
            if ("add".equals(t)) {
                if (!p.getString("k").equals(op.getString("pk"))) continue;
                String id = "t:" + op.getString("id"); boolean have = false;
                for (int j = 0; j < items.length(); j++) if (items.getJSONObject(j).getString("i").equals(id)) have = true;
                if (!have) items.put(new JSONObject().put("i", id).put("x", op.getString("x")).put("d", 0));
            } else mark(items, op, on);
        }
        if ("set".equals(t) && secs != null) for (Iterator<String> k = secs.keys(); k.hasNext(); ) mark(secs.getJSONObject(k.next()).getJSONArray("r"), op, on);
    }

    private static void mark(JSONArray rows, JSONObject op, String day) throws Exception {
        for (int j = 0; j < rows.length(); j++) { JSONObject r = rows.getJSONObject(j); if (r.getString("i").equals(op.getString("i")) && day.equals(r.optString("day", day))) r.put("d", op.getInt("v")); }
    }

    /** Which section a placed widget shows. */
    static String section(Context c, int id) { return c.getSharedPreferences("sections", 0).getString("w" + id, ""); }
    static void section(Context c, int id, String sec) { c.getSharedPreferences("sections", 0).edit().putString("w" + id, sec).commit(); }

    /** The row finished last in a section's widget today, so that one tap can bring it back. */
    static synchronized void lastRow(Context c, String sec, JSONObject row) { try { write(c, "last-" + sec + ".json", row == null ? "{}" : new JSONObject().put("on", today()).put("row", row).toString()); } catch (Exception e) { /* only the undo row is lost */ } }
    static synchronized JSONObject lastRow(Context c, String sec) { try { JSONObject o = new JSONObject(read(c, "last-" + sec + ".json")); return today().equals(o.getString("on")) ? o.getJSONObject("row") : null; } catch (Exception e) { return null; } }

    static String today() {
        Calendar d = Calendar.getInstance();
        return String.format(Locale.US, "%04d-%02d-%02d", d.get(Calendar.YEAR), d.get(Calendar.MONTH) + 1, d.get(Calendar.DAY_OF_MONTH));
    }

    static final String[] PK = { "fajr", "dhuhr", "asr", "maghrib", "isha" };
    static final String[] PN = { "الفجر", "الظهر", "العصر", "المغرب", "العشاء" };
    /** Minutes of the day at which a period starts: the same borders as periodOfTime() in the planner. */
    static final int[] START = { 0, 690, 900, 1035, 1110 };

    static int period() {
        Calendar d = Calendar.getInstance(); int m = d.get(Calendar.HOUR_OF_DAY) * 60 + d.get(Calendar.MINUTE), p = 0;
        for (int i = 0; i < START.length; i++) if (m >= START[i]) p = i;
        return p;
    }

    static long nextBorder() {
        Calendar d = Calendar.getInstance(); int p = period() + 1;
        d.set(Calendar.SECOND, 5); d.set(Calendar.MILLISECOND, 0);
        if (p == START.length) { d.add(Calendar.DAY_OF_MONTH, 1); p = 0; }
        d.set(Calendar.HOUR_OF_DAY, START[p] / 60); d.set(Calendar.MINUTE, START[p] % 60);
        return d.getTimeInMillis();
    }

    static String ar(int n) {
        StringBuilder b = new StringBuilder();
        for (char ch : String.valueOf(n).toCharArray()) b.append(ch >= '0' && ch <= '9' ? (char) (ch - '0' + 0x0660) : ch);
        return b.toString();
    }
}

package com.mukhattati.app;

import android.content.Context;
import android.content.SharedPreferences;
import com.getcapacitor.plugin.WebView;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;
import org.json.JSONObject;

/** Brings the newest planner page from GitHub, so an edit of the planner needs no new APK. The page's address, and so its data, stays the same. */
final class Updater {
    private Updater() {}
    private static final String FROM = "https://raw.githubusercontent.com/arabiatibimutea2-tech/planner/";

    private static SharedPreferences cap(Context c) { return c.getSharedPreferences(WebView.WEBVIEW_PREFS_NAME, Context.MODE_PRIVATE); }
    private static SharedPreferences own(Context c) { return c.getSharedPreferences("updates", Context.MODE_PRIVATE); }
    static String path(Context c) { String p = cap(c).getString(WebView.CAP_SERVER_PATH, ""); return p != null && new File(p, "index.html").exists() ? p : ""; }

    /** A page that did not start twice in a row is dropped for the one inside the APK. */
    static void beforeLaunch(Context c) {
        String p = path(c); if (p.isEmpty()) return;
        int tries = own(c).getInt("tries", 0);
        if (tries >= 2) { own(c).edit().putString("bad", new File(p).getName()).putInt("tries", 0).commit(); cap(c).edit().putString(WebView.CAP_SERVER_PATH, "").commit(); }
        else own(c).edit().putInt("tries", tries + 1).commit();
    }

    static void booted(Context c) { own(c).edit().putInt("tries", 0).apply(); }

    private static JSONObject current(Context c) throws Exception {
        String p = path(c);
        try (InputStream in = p.isEmpty() ? c.getAssets().open("public/version.json") : new FileInputStream(new File(p, "version.json"))) { return new JSONObject(new String(Store.bytes(in), "UTF-8")); }
    }

    private static byte[] get(String url) throws Exception {
        HttpURLConnection h = (HttpURLConnection) new URL(url).openConnection(); h.setConnectTimeout(12000); h.setReadTimeout(30000); h.setUseCaches(false);
        try { if (h.getResponseCode() != 200) throw new Exception("HTTP " + h.getResponseCode()); try (InputStream in = h.getInputStream()) { return Store.bytes(in); } } finally { h.disconnect(); }
    }

    static synchronized boolean fetch(Context c, boolean test) throws Exception {
        String base = FROM + (test ? "android-test/" : "android-web/"); byte[] info = get(base + "version.json?t=" + System.currentTimeMillis() / 60000);
        JSONObject v = new JSONObject(new String(info, "UTF-8")), now = current(c); String name = v.getString("v");
        if (!name.matches("[0-9a-f]{12}") || name.equals(now.getString("v")) || v.getLong("ts") <= now.getLong("ts") || name.equals(own(c).getString("bad", ""))) return false;
        byte[] page = get(base + "index." + name + ".html"); StringBuilder hex = new StringBuilder();
        for (byte b : MessageDigest.getInstance("SHA-256").digest(page)) hex.append(String.format(java.util.Locale.US, "%02x", b));
        if (!hex.toString().equals(v.getString("sha256"))) throw new Exception("checksum");
        File all = new File(c.getFilesDir(), "web"), dir = new File(all, name); drop(dir); String inUse = path(c);
        copy(c, "public", dir); put(new File(dir, "index.html"), page); put(new File(dir, "version.json"), info);
        cap(c).edit().putString(WebView.CAP_SERVER_PATH, dir.getPath()).commit(); own(c).edit().putInt("tries", 0).commit();
        File[] old = all.listFiles(); if (old != null) for (File f : old) if (!f.equals(dir) && !f.getPath().equals(inUse)) drop(f);
        return true;
    }

    private static void put(File f, byte[] b) throws Exception { try (FileOutputStream o = new FileOutputStream(f)) { o.write(b); o.getFD().sync(); } }

    private static void copy(Context c, String from, File to) throws Exception {
        String[] in = c.getAssets().list(from);
        if (in == null || in.length == 0) { try (InputStream s = c.getAssets().open(from)) { put(to, Store.bytes(s)); } return; }
        if (!to.isDirectory() && !to.mkdirs()) throw new Exception("folder"); for (String f : in) copy(c, from + "/" + f, new File(to, f));
    }

    private static void drop(File f) { File[] in = f.listFiles(); if (in != null) for (File x : in) drop(x); f.delete(); }
}

package com.mukhattati.app;

import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Intent;
import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;
import java.lang.ref.WeakReference;

@CapacitorPlugin(name = "Planner")
public class PlannerPlugin extends Plugin {
    private static WeakReference<PlannerPlugin> live = new WeakReference<>(null);
    private String go = "";

    static void tell(String what) { PlannerPlugin p = live.get(); if (p != null) p.notifyListeners(what, new JSObject()); }

    /** Something was done in the widget: tell the page, if it is there. */
    static void ping() { PlannerPlugin p = live.get(); if (p != null) p.notifyListeners("ops", new JSObject()); }

    @Override public void load() { live = new WeakReference<>(this); route(getActivity().getIntent()); }
    @Override protected void handleOnDestroy() { if (live.get() == this) live.clear(); }
    @Override protected void handleOnNewIntent(Intent in) { route(in); notifyListeners("ops", new JSObject()); }

    private void route(Intent in) { String g = in == null ? null : in.getStringExtra("go"); if (g != null) { go = g; in.removeExtra("go"); } }

    @PluginMethod
    public void widget(PluginCall call) {
        try { Store.save(getContext(), call.getString("snap"), call.getString("icons")); TasksWidget.refresh(getContext()); SectionWidget.refresh(getContext()); call.resolve(); } catch (Exception e) { call.reject(String.valueOf(e.getMessage())); }
    }

    @PluginMethod
    public void ops(PluginCall call) {
        JSObject r = new JSObject(); r.put("ops", Store.ops(getContext()).toString()); r.put("go", go); go = ""; r.put("api", 3);
        r.put("placed", TasksWidget.ids(getContext()).length); call.resolve(r);
    }

    @PluginMethod
    public void opsDone(PluginCall call) {
        try { Store.done(getContext(), Long.parseLong(call.getString("upTo", "0"))); call.resolve(); } catch (Exception e) { call.reject(String.valueOf(e.getMessage())); }
    }

    @PluginMethod
    public void pin(PluginCall call) {
        AppWidgetManager m = AppWidgetManager.getInstance(getContext()); String kind = call.getString("kind", "todo"); boolean ok = m.isRequestPinAppWidgetSupported();
        if (ok) ok = "todo".equals(kind) || "tasks".equals(kind) ? m.requestPinAppWidget(new ComponentName(getContext(), TasksWidget.class), null, null) : SectionWidget.pin(getContext(), m, kind);
        JSObject r = new JSObject(); r.put("ok", ok); call.resolve(r);
    }

    @PluginMethod public void booted(PluginCall call) { Updater.booted(getContext()); call.resolve(); }

    @PluginMethod
    public void update(PluginCall call) {
        boolean test = "test".equals(call.getString("channel"));
        new Thread(() -> { JSObject r = new JSObject(); try { r.put("ready", Updater.fetch(getContext(), test)); } catch (Exception e) { r.put("ready", false); r.put("why", String.valueOf(e)); } call.resolve(r); }).start();
    }

    @PluginMethod
    public void reload(PluginCall call) {
        String path = Updater.path(getContext()); call.resolve();
        if (!path.isEmpty()) getActivity().runOnUiThread(() -> getBridge().setServerBasePath(path));
    }

    // ---- alarms that ring for real, and the focus lock ----
    @PluginMethod
    public void alarms(PluginCall call) { try { Alarms.set(getContext(), call.getString("which", "list"), call.getString("list", "[]")); call.resolve(); } catch (Exception e) { call.reject(String.valueOf(e.getMessage())); } }

    @PluginMethod
    public void state(PluginCall call) { JSObject r = new JSObject(); r.put("alarms", Alarms.all(getContext())); r.put("ringing", RingService.on()); r.put("locked", FocusService.on()); android.content.SharedPreferences q = getContext().getSharedPreferences("focus-off", 0); r.put("quitEnd", String.valueOf(q.getLong("end", 0))); r.put("quitAt", String.valueOf(q.getLong("at", 0))); r.put("canLock", FocusService.allowed(getContext())); call.resolve(r); }

    @PluginMethod
    public void ringStart(PluginCall call) { try { if (!RingService.on()) RingService.start(getContext(), call.getString("title", ""), ""); call.resolve(); } catch (RuntimeException e) { call.reject(String.valueOf(e.getMessage())); } }

    @PluginMethod public void ringStop(PluginCall call) { RingService.stop(getContext()); call.resolve(); }

    @PluginMethod
    public void askLock(PluginCall call) {
        try { getActivity().startActivity(new Intent(android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION, android.net.Uri.parse("package:" + getContext().getPackageName()))); call.resolve(); } catch (RuntimeException e) { call.reject(String.valueOf(e.getMessage())); }
    }

    /** Where Android keeps «allow restricted settings» for an app that did not come from a store. */
    @PluginMethod
    public void appInfo(PluginCall call) {
        try { getActivity().startActivity(new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.parse("package:" + getContext().getPackageName()))); call.resolve(); } catch (RuntimeException e) { call.reject(String.valueOf(e.getMessage())); }
    }

    @PluginMethod
    public void lock(PluginCall call) {
        try {
            long end = Long.parseLong(call.getString("end", "0")), total = Long.parseLong(call.getString("total", "1"));
            if (end <= System.currentTimeMillis()) FocusService.off(getContext()); else if (FocusService.allowed(getContext())) FocusService.start(getContext(), end, total, call.getString("text", "")); else { call.reject("permission"); return; }
            call.resolve();
        } catch (RuntimeException e) { call.reject(String.valueOf(e.getMessage())); }
    }
}

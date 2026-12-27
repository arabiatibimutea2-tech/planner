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
        JSObject r = new JSObject(); r.put("ops", Store.ops(getContext()).toString()); r.put("go", go); go = ""; r.put("api", 2);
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
}

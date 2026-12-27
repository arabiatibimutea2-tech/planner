package com.mukhattati.app;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.widget.RemoteViews;
import org.json.JSONArray;

/** The ideas as coloured notes. A tap opens that idea in the planner; the plus writes a new one. */
public class IdeasWidget extends AppWidgetProvider {
    static void refresh(Context c) {
        AppWidgetManager m = AppWidgetManager.getInstance(c); int[] all = m.getAppWidgetIds(new ComponentName(c, IdeasWidget.class));
        if (all.length == 0) return;
        JSONArray ideas = Store.snap(c).optJSONArray("ideas"); int n = ideas == null ? 0 : ideas.length();
        for (int id : all) {
            RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_ideas);
            v.setTextViewText(R.id.w_count, n == 0 ? "" : Store.ar(n));
            v.setTextViewText(R.id.w_empty, ideas == null ? "افتحي مخططي لتظهر أفكارك هنا" : "ما في أفكار بعد. اضغطي ＋ واكتبي أول فكرة.");
            v.setEmptyView(R.id.w_list, R.id.w_empty);
            v.setRemoteAdapter(R.id.w_list, new Intent(c, IdeasList.class).setData(Uri.parse("planner://ideas/" + id)));
            Intent open = new Intent(c, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            v.setPendingIntentTemplate(R.id.w_list, PendingIntent.getActivity(c, 5, open, PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 31 ? PendingIntent.FLAG_MUTABLE : 0)));
            PendingIntent app = PendingIntent.getActivity(c, 6, new Intent(open).putExtra("go", "ideas"), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            v.setOnClickPendingIntent(R.id.w_head, app); v.setOnClickPendingIntent(R.id.w_empty, app);
            Intent add = new Intent(c, QuickAdd.class).putExtra("idea", true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            v.setOnClickPendingIntent(R.id.w_add, PendingIntent.getActivity(c, 7, add, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
            m.updateAppWidget(id, v);
        }
        m.notifyAppWidgetViewDataChanged(all, R.id.w_list);
    }

    @Override public void onUpdate(Context c, AppWidgetManager m, int[] some) { refresh(c); }

    @Override
    public void onReceive(Context c, Intent in) { if (Intent.ACTION_MY_PACKAGE_REPLACED.equals(in.getAction())) refresh(c); else super.onReceive(c, in); }
}

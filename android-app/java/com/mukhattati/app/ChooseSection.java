package com.mukhattati.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.os.Bundle;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import org.json.JSONObject;

/** For a widget placed from the phone's own widget list: which section should it show? */
public class ChooseSection extends Activity {
    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b); JSONObject secs = Store.snap(this).optJSONObject("secs"); List<String> keys = new ArrayList<>(), names = new ArrayList<>();
        if (secs != null) for (Iterator<String> k = secs.keys(); k.hasNext(); ) { String s = k.next(); keys.add(s); names.add(secs.optJSONObject(s).optString("n")); }
        AlertDialog.Builder d = new AlertDialog.Builder(this).setTitle(keys.isEmpty() ? "افتحي مخططي مرة واحدة أولًا" : "أي قسم تريدين؟").setOnDismissListener(x -> finish());
        if (!keys.isEmpty()) d.setItems(names.toArray(new String[0]), (x, at) -> { Store.section(this, getIntent().getIntExtra("id", 0), keys.get(at)); SectionWidget.refresh(this); });
        d.show();
    }
}

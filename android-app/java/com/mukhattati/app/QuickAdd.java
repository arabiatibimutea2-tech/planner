package com.mukhattati.app;

import android.app.Activity;
import android.os.Bundle;
import android.text.InputFilter;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;
import org.json.JSONObject;

/** The small sheet behind the widget's plus: a task for today, without opening the planner. */
public class QuickAdd extends Activity {
    private EditText text;
    private RadioGroup when;
    private boolean idea;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b); setContentView(R.layout.quick_add);
        getWindow().setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.WRAP_CONTENT); getWindow().setGravity(Gravity.BOTTOM);
        text = findViewById(R.id.q_text); when = findViewById(R.id.q_when);
        ((RadioButton) when.getChildAt(Store.period())).setChecked(true);
        findViewById(R.id.q_save).setOnClickListener(v -> save()); findViewById(R.id.q_close).setOnClickListener(v -> finish());
        text.setOnEditorActionListener((v, a, e) -> { if (a == EditorInfo.IME_ACTION_DONE) { save(); return true; } return false; });
        idea = getIntent().getBooleanExtra("idea", false);
        if (idea) {
            ((TextView) findViewById(R.id.q_title)).setText("فكرة جديدة"); when.setVisibility(View.GONE); text.setHint("اكتبي فكرتك…");
            text.setFilters(new InputFilter[] { new InputFilter.LengthFilter(2000) }); text.setImeOptions(EditorInfo.IME_ACTION_NONE);
            text.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES); text.setMinLines(3); text.setMaxLines(6); text.setGravity(Gravity.TOP | Gravity.START);
            text.setPaddingRelative(text.getPaddingStart(), text.getPaddingStart(), text.getPaddingEnd(), text.getPaddingStart()); text.getLayoutParams().height = ViewGroup.LayoutParams.WRAP_CONTENT;
        }
        text.requestFocus();
    }

    private void save() {
        String x = text.getText().toString().trim(); if (x.isEmpty()) { Toast.makeText(this, idea ? "اكتبي الفكرة أولًا" : "اكتبي المهمة أولًا", Toast.LENGTH_SHORT).show(); return; }
        if (idea) {
            try { Store.add(this, new JSONObject().put("t", "idea").put("x", x).put("id", "w" + Long.toString(System.currentTimeMillis(), 36)).put("at", Store.today())); }
            catch (Exception e) { Toast.makeText(this, "تعذّر الحفظ، جربي من التطبيق", Toast.LENGTH_LONG).show(); return; }
            IdeasWidget.refresh(this); PlannerPlugin.ping(); Toast.makeText(this, "انحفظت الفكرة", Toast.LENGTH_SHORT).show(); finish(); return;
        }
        int p = Math.max(0, when.indexOfChild(findViewById(when.getCheckedRadioButtonId())));
        try {
            Store.add(this, new JSONObject().put("t", "add").put("day", Store.today()).put("pk", Store.PK[p]).put("x", x).put("id", "w" + Long.toString(System.currentTimeMillis(), 36)));
        } catch (Exception e) { Toast.makeText(this, "تعذّر الحفظ، جربي من التطبيق", Toast.LENGTH_LONG).show(); return; }
        TasksWidget.refresh(this); PlannerPlugin.ping(); Toast.makeText(this, "أُضيفت إلى " + Store.PN[p], Toast.LENGTH_SHORT).show(); finish();
    }
}

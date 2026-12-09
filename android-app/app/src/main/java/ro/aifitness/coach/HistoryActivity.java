package ro.aifitness.coach;

import android.os.Bundle;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.card.MaterialCardView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class HistoryActivity extends AppCompatActivity {
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private LinearLayout list;

    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        list = ActivityUi.root(this, "Planuri anterioare", "Revizitează planurile pe care le-ai generat.");
        ActivityUi.secondaryButton(this, list, "Creează un plan nou").setOnClickListener(v -> startActivity(new android.content.Intent(this, ProfileActivity.class)));
        load();
    }

    private void load() {
        TextView loading = ActivityUi.text(this, "Se încarcă planurile…", 14, false);
        loading.setTextColor(ActivityUi.MUTED);
        list.addView(loading);
        io.execute(() -> {
            try {
                JSONArray items = ApiClient.request(this, "/api/plans", "GET", null, true).optJSONArray("items");
                runOnUiThread(() -> {
                    list.removeView(loading);
                    if (items == null || items.length() == 0) {
                        TextView empty = ActivityUi.text(this, "Încă nu ai planuri salvate. Generează primul plan ca să îl găsești aici.", 15, false);
                        empty.setTextColor(ActivityUi.MUTED);
                        list.addView(empty);
                        return;
                    }
                    for (int i = 0; i < items.length(); i++) addItem(items.optJSONObject(i));
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    list.removeView(loading);
                    TextView error = ActivityUi.text(this, e.getMessage() == null ? "Nu am putut încărca planurile." : e.getMessage(), 14, false);
                    error.setTextColor(ActivityUi.MUTED);
                    list.addView(error);
                });
            }
        });
    }

    private void addItem(JSONObject item) {
        if (item == null) return;
        MaterialCardView card = ActivityUi.card(this);
        LinearLayout body = ActivityUi.column(this);
        body.setPadding(ActivityUi.dp(this, 16), ActivityUi.dp(this, 15), ActivityUi.dp(this, 16), ActivityUi.dp(this, 15));
        String goal = goalLabel(item.optString("goal", ""));
        body.addView(ActivityUi.text(this, goal, 17, true));
        String meta = String.format(java.util.Locale.getDefault(), "IMC %.1f  ·  %d kcal / zi", item.optDouble("bmi"), item.optInt("estimatedCalories"));
        TextView metrics = ActivityUi.text(this, meta, 13, false);
        metrics.setTextColor(ActivityUi.ACCENT);
        metrics.setPadding(0, ActivityUi.dp(this, 6), 0, ActivityUi.dp(this, 5));
        body.addView(metrics);
        TextView created = ActivityUi.text(this, item.optString("createdAt", ""), 12, false);
        created.setTextColor(ActivityUi.MUTED);
        body.addView(created);
        card.addView(body);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = ActivityUi.dp(this, 10);
        list.addView(card, p);
    }

    private String goalLabel(String key) {
        switch (key) {
            case "LOSE": return "Slăbire";
            case "MUSCLE": return "Masă musculară";
            case "MAINTAIN": return "Menținere";
            case "ENDURANCE": return "Anduranță";
            default: return key.isEmpty() ? "Plan personalizat" : key;
        }
    }

    @Override protected void onDestroy() { super.onDestroy(); io.shutdownNow(); }
}

package ro.aifitness.coach;

import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;

import com.mikepenz.iconics.IconicsDrawable;
import org.json.JSONArray;
import org.json.JSONObject;

import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class PlanActivity extends AppCompatActivity {
    private JSONObject plan;
    private JSONArray mealPlan;
    private JSONArray dailyTotals;
    private LinearLayout dayButtons, dailySummary, mealContainer;
    private int selectedDay = 1;
    private int periodDays = 1;
    private final ExecutorService imageIo = Executors.newFixedThreadPool(2);

    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout l = ActivityUi.root(this, "Planul tău", "Mese reale din baza locală, porționate pentru tine.");
        try {
            plan = new JSONObject(getIntent().getStringExtra("plan"));
            mealPlan = plan.optJSONArray("mealPlan");
            dailyTotals = plan.optJSONArray("dailyTotals");
            periodDays = plan.optInt("periodDays", mealPlan == null || mealPlan.length() <= 1 ? 1 : 7);
            selectedDay = b == null ? firstDay() : b.getInt("selectedDay", firstDay());
            addSummary(l);
            addNutritionTargets(l);
            addMealPlan(l);
            addSafetyNotes(l);
            addValidationIssues(l);
            String overview = plan.optString("plan", "");
            if (!overview.trim().isEmpty()) addOverview(l, overview);
            ActivityUi.button(this, l, "Vezi planurile anterioare").setOnClickListener(v -> startActivity(new android.content.Intent(this, HistoryActivity.class)));
            ActivityUi.secondaryButton(this, l, "Înapoi la început").setOnClickListener(v -> {
                android.content.Intent home = new android.content.Intent(this, MainActivity.class);
                home.addFlags(android.content.Intent.FLAG_ACTIVITY_CLEAR_TOP);
                startActivity(home);
                finish();
            });
        } catch (Exception e) {
            l.addView(ActivityUi.text(this, "Nu am putut afișa planul. Încearcă să îl generezi din nou.", 15, false));
        }
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putInt("selectedDay", selectedDay);
    }

    private void addSummary(LinearLayout parent) {
        MaterialCardView card = ActivityUi.card(this);
        card.setCardBackgroundColor(ActivityUi.SURFACE_RAISED);
        LinearLayout body = ActivityUi.column(this);
        body.setPadding(ActivityUi.dp(this, 18), ActivityUi.dp(this, 18), ActivityUi.dp(this, 18), ActivityUi.dp(this, 18));
        TextView heading = ActivityUi.text(this, periodDays == 1 ? "PLAN PENTRU O ZI" : "PLAN PENTRU 7 ZILE", 12, true);
        heading.setTextColor(ActivityUi.ACCENT);
        heading.setLetterSpacing(.08f);
        body.addView(heading);
        String bmi = plan.has("bmi") ? String.format(Locale.getDefault(), "%.1f", plan.optDouble("bmi")) : "—";
        TextView stats = ActivityUi.text(this, "IMC " + bmi + "   ·   Reper energetic " + plan.optInt("estimatedCalories") + " kcal", 14, false);
        stats.setTextColor(ActivityUi.MUTED);
        stats.setPadding(0, ActivityUi.dp(this, 8), 0, 0);
        body.addView(stats);
        card.addView(body);
        parent.addView(card);
    }

    private void addMealPlan(LinearLayout parent) {
        ActivityUi.section(this, parent, periodDays == 1 ? "MENIUL ZILEI" : "MENIUL SĂPTĂMÂNII");
        if (mealPlan == null || mealPlan.length() == 0) {
            TextView empty = ActivityUi.text(this, "Planul nu conține mese detaliate momentan.", 14, false);
            empty.setTextColor(ActivityUi.MUTED);
            parent.addView(empty);
            return;
        }

        if (periodDays > 1) {
            HorizontalScrollView horizontal = new HorizontalScrollView(this);
            horizontal.setHorizontalScrollBarEnabled(false);
            dayButtons = ActivityUi.row(this);
            horizontal.addView(dayButtons);
            LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(-1, -2);
            hp.bottomMargin = ActivityUi.dp(this, 12);
            parent.addView(horizontal, hp);
            renderDayButtons();
        }
        dailySummary = ActivityUi.column(this);
        mealContainer = ActivityUi.column(this);
        parent.addView(dailySummary);
        parent.addView(mealContainer);
        renderSelectedDay();
    }

    private void addNutritionTargets(LinearLayout parent) {
        JSONObject targets = plan.optJSONObject("nutritionTargets");
        if (targets == null) return;
        ActivityUi.section(this, parent, "ȚINTE ZILNICE ESTIMATIVE");
        String text = targets.optInt("calories") + " kcal  ·  Proteine " + Math.round(targets.optDouble("proteinG"))
                + " g  ·  Carbohidrați " + Math.round(targets.optDouble("carbsG")) + " g  ·  Grăsimi "
                + Math.round(targets.optDouble("fatG")) + " g";
        MaterialCardView card = ActivityUi.card(this);
        TextView summary = ActivityUi.text(this, text, 14, true);
        summary.setPadding(ActivityUi.dp(this, 16), ActivityUi.dp(this, 16), ActivityUi.dp(this, 16), ActivityUi.dp(this, 16));
        card.addView(summary);
        parent.addView(card);
    }

    private void addValidationIssues(LinearLayout parent) {
        JSONArray issues = plan.optJSONArray("validationIssues");
        if (issues == null || issues.length() == 0) return;
        ActivityUi.section(this, parent, "AJUSTĂRI ȘI AVERTISMENTE");
        for (int i = 0; i < issues.length(); i++) {
            JSONObject issue = issues.optJSONObject(i);
            if (issue == null) continue;
            MaterialCardView card = ActivityUi.choice(this, "faw-triangle-exclamation", "Verifică planul", issue.optString("message"), false);
            card.setClickable(false);
            parent.addView(card);
        }
    }

    private void renderDayButtons() {
        dayButtons.removeAllViews();
        int maxDay = Math.max(1, periodDays);
        for (int day = 1; day <= maxDay; day++) {
            final int selected = day;
            MaterialButton button = new MaterialButton(this);
            button.setText("Ziua " + day);
            button.setTextSize(13);
            button.setCornerRadius(ActivityUi.dp(this, 14));
            button.setInsetTop(0);
            button.setInsetBottom(0);
            boolean isSelected = day == selectedDay;
            button.setBackgroundTintList(android.content.res.ColorStateList.valueOf(isSelected ? ActivityUi.ACCENT : ActivityUi.SURFACE_RAISED));
            button.setTextColor(isSelected ? ActivityUi.BG : ActivityUi.TEXT);
            button.setMinHeight(ActivityUi.dp(this, 48));
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, -2);
            p.rightMargin = ActivityUi.dp(this, 8);
            dayButtons.addView(button, p);
            button.setOnClickListener(v -> { selectedDay = selected; renderDayButtons(); renderSelectedDay(); });
        }
    }

    private void renderSelectedDay() {
        dailySummary.removeAllViews();
        mealContainer.removeAllViews();
        JSONObject day = dayObject(selectedDay);
        if (day == null) {
            TextView missing = ActivityUi.text(this, "Mesele pentru această zi nu sunt disponibile.", 14, false);
            missing.setTextColor(ActivityUi.MUTED);
            mealContainer.addView(missing);
            return;
        }
        JSONObject totals = dailyTotal(selectedDay);
        if (totals == null) totals = day.optJSONObject("totals");
        if (totals != null) addDailyTotals(totals);
        JSONArray meals = day.optJSONArray("meals");
        if (meals == null || meals.length() == 0) {
            TextView missing = ActivityUi.text(this, "Nu sunt mese detaliate pentru această zi.", 14, false);
            missing.setTextColor(ActivityUi.MUTED);
            mealContainer.addView(missing);
            return;
        }
        for (String slot : new String[]{"BREAKFAST", "LUNCH", "DINNER", "SNACK"}) {
            for (int i = 0; i < meals.length(); i++) {
                JSONObject meal = meals.optJSONObject(i);
                if (meal != null && slot.equalsIgnoreCase(meal.optString("slot"))) addMealCard(mealContainer, meal);
            }
        }
        for (int i = 0; i < meals.length(); i++) {
            JSONObject meal = meals.optJSONObject(i);
            if (meal != null && !isKnownSlot(meal.optString("slot"))) addMealCard(mealContainer, meal);
        }
    }

    private void addDailyTotals(JSONObject totals) {
        MaterialCardView card = ActivityUi.card(this);
        LinearLayout body = ActivityUi.column(this);
        body.setPadding(ActivityUi.dp(this, 18), ActivityUi.dp(this, 16), ActivityUi.dp(this, 18), ActivityUi.dp(this, 16));
        TextView title = ActivityUi.text(this, "TOTALUL ZILEI", 11, true);
        title.setLetterSpacing(.08f);
        title.setTextColor(ActivityUi.MUTED);
        body.addView(title);
        TextView kcal = ActivityUi.text(this, format(totals.optDouble("kcal"), 0) + " kcal", 28, true);
        kcal.setTextColor(ActivityUi.ACCENT);
        kcal.setPadding(0, ActivityUi.dp(this, 4), 0, ActivityUi.dp(this, 7));
        body.addView(kcal);
        body.addView(ActivityUi.text(this, macroText(totals), 13, false));
        card.addView(body);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.bottomMargin = ActivityUi.dp(this, 14);
        dailySummary.addView(card, p);
    }

    private void addMealCard(LinearLayout parent, JSONObject meal) {
        MaterialCardView card = ActivityUi.card(this);
        LinearLayout body = ActivityUi.column(this);
        body.setPadding(ActivityUi.dp(this, 16), ActivityUi.dp(this, 16), ActivityUi.dp(this, 16), ActivityUi.dp(this, 16));

        LinearLayout header = ActivityUi.row(this);
        TextView title = ActivityUi.text(this, slotLabel(meal.optString("slot")), 18, true);
        title.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1));
        header.addView(title);
        JSONObject totals = meal.optJSONObject("totals");
        if (totals != null) {
            TextView kcal = ActivityUi.text(this, format(totals.optDouble("kcal"), 0) + " kcal", 14, true);
            kcal.setTextColor(ActivityUi.ACCENT);
            header.addView(kcal);
        }
        body.addView(header);
        if (totals != null) {
            TextView macros = ActivityUi.text(this, macroText(totals), 12, false);
            macros.setTextColor(ActivityUi.MUTED);
            macros.setPadding(0, ActivityUi.dp(this, 4), 0, ActivityUi.dp(this, 8));
            body.addView(macros);
        }

        JSONArray items = meal.optJSONArray("items");
        if (items == null || items.length() == 0) {
            TextView empty = ActivityUi.text(this, "Masa nu conține alimente detaliate.", 13, false);
            empty.setTextColor(ActivityUi.MUTED);
            body.addView(empty);
        } else {
            for (int i = 0; i < items.length(); i++) {
                JSONObject item = items.optJSONObject(i);
                if (item != null) addFoodRow(body, item);
            }
        }
        card.addView(body);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.bottomMargin = ActivityUi.dp(this, 12);
        parent.addView(card, p);
    }

    private void addFoodRow(LinearLayout parent, JSONObject item) {
        boolean stacked = ActivityUi.stackControls(this);
        LinearLayout row = stacked ? ActivityUi.column(this) : ActivityUi.row(this);
        MaterialCardView imageCard = ActivityUi.card(this);
        imageCard.setCardBackgroundColor(ActivityUi.SURFACE_RAISED);
        imageCard.setRadius(ActivityUi.dp(this, 14));
        ImageView image = new ImageView(this);
        image.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        IconicsDrawable illustration = new IconicsDrawable(this, iconForFood(item.optString("name", "")));
        illustration.setSizeXPx(ActivityUi.dp(this, 34));
        illustration.setSizeYPx(ActivityUi.dp(this, 34));
        illustration.setColorList(android.content.res.ColorStateList.valueOf(ActivityUi.ACCENT));
        image.setImageDrawable(illustration);
        String foodName = item.optString("name", "aliment");
        Object rawFoodId = item.opt("foodId");
        String foodId = rawFoodId instanceof String ? (String) rawFoodId : "";
        image.setTag(foodId);
        image.setContentDescription("Ilustrație pentru " + foodName + (foodId.trim().isEmpty() ? "" : ", ID " + foodId));
        Object rawImageUrl = item.opt("imageUrl");
        String imageUrl = rawImageUrl instanceof String ? ((String) rawImageUrl).trim() : "";
        if (!imageUrl.trim().isEmpty()) {
            image.setScaleType(ImageView.ScaleType.CENTER_CROP);
            loadFoodImage(imageUrl, image);
        }
        imageCard.addView(image, new MaterialCardView.LayoutParams(ActivityUi.dp(this, 76), ActivityUi.dp(this, 76)));
        LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(ActivityUi.dp(this, 76), ActivityUi.dp(this, 76));
        if (stacked) ip.bottomMargin = ActivityUi.dp(this, 8);
        else ip.setMarginEnd(ActivityUi.dp(this, 13));
        row.addView(imageCard, ip);

        LinearLayout details = ActivityUi.column(this);
        details.addView(ActivityUi.text(this, item.optString("name", "Aliment"), 15, true));
        double grams = item.optDouble("grams", 0);
        TextView serving = ActivityUi.text(this, format(grams, grams == Math.rint(grams) ? 0 : 1) + " g per porție", 12, false);
        serving.setTextColor(ActivityUi.MUTED);
        serving.setPadding(0, ActivityUi.dp(this, 3), 0, ActivityUi.dp(this, 4));
        details.addView(serving);
        JSONObject nutrients = item.optJSONObject("nutrients");
        if (nutrients != null) {
            TextView kcal = ActivityUi.text(this, format(nutrients.optDouble("kcal"), 0) + " kcal", 13, true);
            kcal.setTextColor(ActivityUi.ACCENT);
            details.addView(kcal);
            TextView macros = ActivityUi.text(this, macroText(nutrients), 11, false);
            macros.setTextColor(ActivityUi.MUTED);
            details.addView(macros);
        }
        row.addView(details, stacked ? new LinearLayout.LayoutParams(-1, -2)
                : new LinearLayout.LayoutParams(0, -2, 1));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = ActivityUi.dp(this, 10);
        parent.addView(row, p);
        View divider = new View(this);
        divider.setBackgroundColor(ActivityUi.BORDER);
        LinearLayout.LayoutParams dp = new LinearLayout.LayoutParams(-1, ActivityUi.dp(this, 1));
        dp.topMargin = ActivityUi.dp(this, 10);
        parent.addView(divider, dp);
    }

    private void loadFoodImage(String imageUrl, ImageView target) {
        imageIo.execute(() -> {
            HttpURLConnection connection = null;
            try {
                connection = (HttpURLConnection) new URL(imageUrl).openConnection();
                connection.setConnectTimeout(3500);
                connection.setReadTimeout(3500);
                connection.setInstanceFollowRedirects(true);
                connection.connect();
                if (connection.getResponseCode() < 200 || connection.getResponseCode() >= 300) return;
                try (InputStream input = connection.getInputStream()) {
                    android.graphics.Bitmap bitmap = android.graphics.BitmapFactory.decodeStream(input);
                    if (bitmap != null) runOnUiThread(() -> target.setImageBitmap(bitmap));
                }
            } catch (Exception ignored) {
                // Keep the local food category illustration when the optional image is unavailable.
            } finally {
                if (connection != null) connection.disconnect();
            }
        });
    }

    private void addSafetyNotes(LinearLayout parent) {
        JSONArray notes = plan.optJSONArray("safetyNotes");
        if (notes == null || notes.length() == 0) return;
        ActivityUi.section(this, parent, "DE REȚINUT");
        for (int i = 0; i < notes.length(); i++) {
            MaterialCardView note = ActivityUi.choice(this, "faw-info-circle", "Recomandare", notes.optString(i), false);
            note.setClickable(false);
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
            p.bottomMargin = ActivityUi.dp(this, 8);
            parent.addView(note, p);
        }
    }

    private void addOverview(LinearLayout parent, String overview) {
        ActivityUi.section(this, parent, "RECOMANDAREA COACH-ULUI");
        MaterialCardView card = ActivityUi.card(this);
        TextView text = ActivityUi.text(this, overview, 14, false);
        text.setLineSpacing(ActivityUi.dp(this, 3), 1f);
        text.setPadding(ActivityUi.dp(this, 16), ActivityUi.dp(this, 16), ActivityUi.dp(this, 16), ActivityUi.dp(this, 16));
        card.addView(text);
        parent.addView(card);
    }

    private JSONObject dayObject(int day) {
        if (mealPlan == null) return null;
        for (int i = 0; i < mealPlan.length(); i++) {
            JSONObject candidate = mealPlan.optJSONObject(i);
            if (candidate != null && candidate.optInt("day", i + 1) == day) return candidate;
        }
        return null;
    }

    private JSONObject dailyTotal(int day) {
        if (dailyTotals == null) return null;
        for (int i = 0; i < dailyTotals.length(); i++) {
            JSONObject candidate = dailyTotals.optJSONObject(i);
            if (candidate != null && candidate.optInt("day", i + 1) == day) return candidate;
        }
        return null;
    }

    private int firstDay() {
        if (mealPlan == null || mealPlan.length() == 0) return 1;
        JSONObject first = mealPlan.optJSONObject(0);
        return first == null ? 1 : first.optInt("day", 1);
    }

    private boolean isKnownSlot(String slot) {
        return "BREAKFAST".equalsIgnoreCase(slot) || "LUNCH".equalsIgnoreCase(slot) || "DINNER".equalsIgnoreCase(slot) || "SNACK".equalsIgnoreCase(slot);
    }

    private String slotLabel(String slot) {
        switch (slot.toUpperCase(Locale.ROOT)) {
            case "BREAKFAST": return "Mic dejun";
            case "LUNCH": return "Prânz";
            case "DINNER": return "Cină";
            case "SNACK": return "Gustare";
            default: return slot.isEmpty() ? "Masă" : slot;
        }
    }

    private String iconForFood(String rawName) {
        String name = rawName.toLowerCase(Locale.ROOT);
        if (name.contains("fish") || name.contains("salmon") || name.contains("tuna") || name.contains("pește")) return "faw-fish";
        if (name.contains("chicken") || name.contains("turkey") || name.contains("pui") || name.contains("curcan")) return "faw-drumstick-bite";
        if (name.contains("egg") || name.contains("ou")) return "faw-egg";
        if (name.contains("milk") || name.contains("cheese") || name.contains("yogurt") || name.contains("lactate")) return "faw-cheese";
        if (name.contains("bread") || name.contains("rice") || name.contains("oat") || name.contains("cereal")) return "faw-bread-slice";
        if (name.contains("apple") || name.contains("banana") || name.contains("fruit") || name.contains("măr") || name.contains("banană")) return "faw-apple-alt";
        if (name.contains("beef") || name.contains("pork") || name.contains("steak") || name.contains("carne")) return "faw-hamburger";
        if (name.contains("carrot") || name.contains("vegetable") || name.contains("salad") || name.contains("legum")) return "faw-carrot";
        return "faw-utensils";
    }

    private String macroText(JSONObject source) {
        return "Proteine " + format(source.optDouble("proteinG"), 1) + " g   ·   Carbohidrați "
                + format(source.optDouble("carbsG"), 1) + " g   ·   Grăsimi "
                + format(source.optDouble("fatG"), 1) + " g";
    }

    private String format(double value, int decimals) {
        return String.format(Locale.getDefault(), decimals == 0 ? "%.0f" : "%.1f", value);
    }

    @Override protected void onDestroy() { super.onDestroy(); imageIo.shutdownNow(); }
}

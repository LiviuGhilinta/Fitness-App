package ro.aifitness.coach;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Build;
import android.view.Gravity;
import android.view.View;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.google.android.material.card.MaterialCardView;
import com.mikepenz.iconics.IconicsDrawable;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.NumberFormat;
import java.util.Locale;

final class DashboardView {
    private final MainActivity activity;
    private final NumberFormat numbers = NumberFormat.getNumberInstance(Locale.forLanguageTag("ro-RO"));

    private DashboardView(MainActivity activity) {
        this.activity = activity;
        numbers.setMaximumFractionDigits(1);
    }

    static View create(MainActivity activity, JSONObject plan) {
        return new DashboardView(activity).build(plan);
    }

    private View build(JSONObject plan) {
        ScrollView scroll = new ScrollView(activity);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(ActivityUi.BG);
        LinearLayout page = ActivityUi.column(activity);
        page.setPadding(0, dp(22), 0, dp(28));
        scroll.addView(page);
        TextView title = label("Acasă", 32, true, ActivityUi.TEXT);
        inset(page, title);
        header(page, "Mesele tale");

        LinearLayout meals = shelf(page);
        JSONArray days = plan == null ? null : plan.optJSONArray("mealPlan");
        for (int d = 0; days != null && d < days.length(); d++) {
            JSONObject day = days.optJSONObject(d);
            if (day == null) continue;
            JSONArray slots = day.optJSONArray("meals");
            for (int s = 0; slots != null && s < slots.length(); s++) {
                JSONObject meal = slots.optJSONObject(s);
                if (meal == null) continue;
                JSONArray items = meal.optJSONArray("items");
                for (int i = 0; items != null && i < items.length(); i++) {
                    JSONObject item = items.optJSONObject(i);
                    if (item != null && !item.isNull("name") && !item.optString("name").trim().isEmpty()) {
                        foodCard(meals, day.optInt("day", d + 1), meal.optString("slot"), item);
                    }
                }
            }
        }
        LinearLayout actions = ActivityUi.column(activity);
        inset(page, actions);
        if (meals.getChildCount() == 0) {
            ((View) meals.getParent()).setVisibility(View.GONE);
            TextView empty = label("Generează primul plan pentru a vedea aici mesele și porțiile tale.", 15, false, ActivityUi.MUTED);
            actions.addView(empty);
            ActivityUi.button(activity, actions, "Creează planul").setOnClickListener(v ->
                    activity.startActivity(new Intent(activity, ProfileActivity.class)));
        } else {
            ActivityUi.secondaryButton(activity, actions, "Deschide planul complet").setOnClickListener(v ->
                    activity.startActivity(new Intent(activity, PlanActivity.class).putExtra("plan", plan.toString())));
        }

        ActivityUi.secondaryButton(activity, actions, "Preferințe alimentare").setOnClickListener(v ->
                activity.startActivity(new Intent(activity, FoodPreferenceActivity.class)));

        header(page, "Antrenamente");
        LinearLayout workouts = shelf(page);
        workoutCard(workouts, "Forță", "faw-dumbbell");
        workoutCard(workouts, "Cardio", "faw-running");
        workoutCard(workouts, "Mobilitate", "faw-walking");
        return scroll;
    }

    private void foodCard(LinearLayout shelf, int day, String slot, JSONObject item) {
        MaterialCardView card = ActivityUi.card(activity);
        LinearLayout body = ActivityUi.column(activity);
        card.addView(body);

        String slotLabel;
        String icon;
        switch (slot) {
            case "BREAKFAST": slotLabel = "Mic dejun"; icon = "faw-mug-hot"; break;
            case "LUNCH": slotLabel = "Prânz"; icon = "faw-utensils"; break;
            case "DINNER": slotLabel = "Cină"; icon = "faw-moon"; break;
            case "SNACK": slotLabel = "Gustare"; icon = "faw-apple-alt"; break;
            default: slotLabel = "Masă"; icon = "faw-utensils";
        }

        String id = item.optString("foodId");
        int photo = id.matches("[0-9]+")
                ? activity.getResources().getIdentifier("food_" + id, "drawable", activity.getPackageName()) : 0;
        if (photo != 0) {
            ImageView image = new ImageView(activity);
            image.setScaleType(ImageView.ScaleType.CENTER_CROP);
            image.setImageResource(photo);
            image.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            body.addView(image, new LinearLayout.LayoutParams(-1, dp(100)));
        }

        LinearLayout details = ActivityUi.column(activity);
        details.setPadding(dp(16), dp(14), dp(16), dp(16));
        body.addView(details);
        LinearLayout top = ActivityUi.row(activity);
        details.addView(top);
        top.addView(glyph(icon, 19, ActivityUi.ACCENT), new LinearLayout.LayoutParams(dp(24), dp(28)));
        TextView overline = label(slotLabel + " · Ziua " + day, 13, true, ActivityUi.ACCENT);
        overline.setPadding(dp(7), 0, 0, 0);
        top.addView(overline);
        TextView name = label(item.optString("name"), 20, true, ActivityUi.TEXT);
        name.setPadding(0, dp(8), 0, dp(8));
        details.addView(name);

        JSONObject nutrients = item.optJSONObject("nutrients");
        String kcal = quantity(nutrients, "kcal", " kcal");
        String portion = quantity(item, "grams", " g");
        String sizes = join(kcal, portion);
        if (!sizes.isEmpty()) details.addView(label(sizes, 15, true, ActivityUi.TEXT));
        if (nutrients != null) {
            String macros = join(macro("Proteine", nutrients, "proteinG"),
                    macro("Carbohidrați", nutrients, "carbsG"), macro("Grăsimi", nutrients, "fatG"));
            if (!macros.isEmpty()) {
                TextView text = label(macros, 13, false, ActivityUi.MUTED);
                text.setPadding(0, dp(8), 0, 0);
                details.addView(text);
            }
        }
        addCard(shelf, card, 266);
    }

    private void workoutCard(LinearLayout shelf, String title, String icon) {
        MaterialCardView card = ActivityUi.card(activity);
        LinearLayout body = ActivityUi.column(activity);
        body.setPadding(dp(16), dp(16), dp(16), dp(18));
        LinearLayout top = ActivityUi.row(activity);
        top.addView(glyph(icon, 22, ActivityUi.MUTED), new LinearLayout.LayoutParams(dp(26), dp(28)));
        TextView soon = label("SOON", 12, true, ActivityUi.MUTED);
        soon.setLetterSpacing(.08f);
        soon.setGravity(Gravity.END);
        top.addView(soon, new LinearLayout.LayoutParams(0, -2, 1));
        body.addView(top);
        TextView name = label(title, 18, true, ActivityUi.TEXT);
        name.setPadding(0, dp(18), 0, 0);
        body.addView(name);
        card.addView(body);
        addCard(shelf, card, 176);
    }

    private LinearLayout shelf(LinearLayout page) {
        HorizontalScrollView scroll = new HorizontalScrollView(activity);
        scroll.setHorizontalScrollBarEnabled(true);
        LinearLayout row = ActivityUi.row(activity);
        row.setGravity(Gravity.TOP | Gravity.START);
        row.setPadding(dp(20), 0, dp(8), dp(8));
        scroll.addView(row);
        page.addView(scroll, new LinearLayout.LayoutParams(-1, -2));
        return row;
    }

    private void header(LinearLayout parent, String text) {
        TextView title = label(text, 22, true, ActivityUi.TEXT);
        title.setPadding(0, dp(22), 0, dp(12));
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) title.setAccessibilityHeading(true);
        inset(parent, title);
    }

    private void inset(LinearLayout parent, View view) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.setMarginStart(dp(20));
        params.setMarginEnd(dp(20));
        parent.addView(view, params);
    }

    private void addCard(LinearLayout row, View card, int preferredWidthDp) {
        int screenWidth = activity.getResources().getConfiguration().screenWidthDp;
        int width = screenWidth > 0 ? Math.min(preferredWidthDp, Math.max(140, screenWidth - 68)) : preferredWidthDp;
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(dp(width), -2);
        params.setMarginEnd(dp(12));
        row.addView(card, params);
    }

    private ImageView glyph(String icon, int size, int color) {
        ImageView view = new ImageView(activity);
        IconicsDrawable drawable = new IconicsDrawable(activity, icon);
        drawable.setSizeXPx(dp(size));
        drawable.setSizeYPx(dp(size));
        drawable.setColorList(ColorStateList.valueOf(color));
        view.setImageDrawable(drawable);
        view.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        view.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        return view;
    }

    private String quantity(JSONObject from, String key, String unit) {
        if (from == null) return "";
        double value = from.optDouble(key, Double.NaN);
        return Double.isNaN(value) || Double.isInfinite(value) || value < 0 ? "" : numbers.format(value) + unit;
    }

    private String macro(String title, JSONObject nutrients, String key) {
        String value = quantity(nutrients, key, " g");
        return value.isEmpty() ? "" : title + " " + value;
    }

    private static String join(String... parts) {
        StringBuilder text = new StringBuilder();
        for (String part : parts) {
            if (part.isEmpty()) continue;
            if (text.length() > 0) text.append(" · ");
            text.append(part);
        }
        return text.toString();
    }

    private TextView label(String value, int size, boolean bold, int color) {
        TextView text = ActivityUi.text(activity, value, size, bold);
        text.setTextColor(color);
        return text;
    }

    private int dp(int value) { return ActivityUi.dp(activity, value); }
}

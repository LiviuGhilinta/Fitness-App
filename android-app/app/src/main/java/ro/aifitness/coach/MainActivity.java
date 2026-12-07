package ro.aifitness.coach;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.InsetDrawable;
import android.graphics.drawable.LayerDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.navigation.NavigationBarView;
import com.mikepenz.iconics.IconicsDrawable;

import org.json.JSONObject;

import java.text.NumberFormat;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

public class MainActivity extends AppCompatActivity {
    private static final int HOME = 1, CAMERA = 2, PROFILE = 3;
    private static final String STATE_TAB = "main.selectedTab";
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private Future<?> profileRequest;
    private int profileVersion;
    private FrameLayout content;
    private BottomNavigationView navigation;
    private View dashboard;
    private String dashboardData;
    private int tab = HOME;
    private boolean resumed;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        LinearLayout shell = ActivityUi.column(this);
        shell.setBackgroundColor(ActivityUi.BG);
        ViewCompat.setOnApplyWindowInsetsListener(shell, (v, insets) -> {
            Insets safe = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            v.setPadding(safe.left, safe.top, safe.right, safe.bottom);
            return WindowInsetsCompat.CONSUMED;
        });
        content = new FrameLayout(this);
        shell.addView(content, new LinearLayout.LayoutParams(-1, 0, 1));
        View divider = new View(this);
        divider.setBackgroundColor(ActivityUi.BORDER);
        shell.addView(divider, new LinearLayout.LayoutParams(-1, dp(1)));
        navigation = new BottomNavigationView(this);
        navigation.setBackgroundColor(ActivityUi.SURFACE);
        navigation.setLabelVisibilityMode(NavigationBarView.LABEL_VISIBILITY_LABELED);
        navigation.setItemHorizontalTranslationEnabled(false);
        navigation.setItemIconTintList(null);
        navigation.setItemIconSize(dp(38));
        navigation.setItemTextColor(new ColorStateList(
                new int[][] {new int[]{android.R.attr.state_checked}, new int[]{}},
                new int[] {ActivityUi.ACCENT, ActivityUi.MUTED}));
        navigation.setItemActiveIndicatorColor(ColorStateList.valueOf(ActivityUi.BORDER));
        navigation.getMenu().add(0, HOME, 0, "Acasă").setIcon(navIcon("faw-home", false));
        navigation.getMenu().add(0, CAMERA, 1, "Cameră").setIcon(navIcon("faw-camera", true));
        navigation.getMenu().add(0, PROFILE, 2, "Profil").setIcon(navIcon("faw-user", false));
        shell.addView(navigation, new LinearLayout.LayoutParams(-1, -2));
        setContentView(shell);
        if (state != null) tab = state.getInt(STATE_TAB, HOME);
        navigation.setSelectedItemId(tab);
        navigation.setOnItemSelectedListener(item -> {
            if (item.getItemId() != tab) {
                tab = item.getItemId();
                if (resumed) showTab();
            }
            return true;
        });
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override public void handleOnBackPressed() {
                if (tab != HOME) navigation.setSelectedItemId(HOME);
                else finish();
            }
        });
    }

    private Drawable navIcon(String name, boolean camera) {
        int size = dp(camera ? 23 : 24);
        IconicsDrawable icon = new IconicsDrawable(this, name);
        icon.setColorList(ColorStateList.valueOf(camera ? ActivityUi.BG : ActivityUi.TEXT));
        icon.setSizeXPx(size);
        icon.setSizeYPx(size);
        Drawable inset = new InsetDrawable(icon, dp(camera ? 8 : 7));
        if (!camera) return inset;
        GradientDrawable tile = new GradientDrawable();
        tile.setColor(ActivityUi.ACCENT);
        tile.setCornerRadius(dp(13));
        return new LayerDrawable(new Drawable[]{tile, inset});
    }

    @Override protected void onResume() {
        super.onResume();
        try {
            if (TokenStore.read(this) == null) { toLogin(); return; }
        } catch (Exception e) { toLogin(); return; }
        resumed = true;
        showTab();
    }

    private void showTab() {
        cancelProfileRequest();
        content.removeAllViews();
        if (tab == HOME) {
            JSONObject plan = LatestPlanStore.read(this);
            String data = plan == null ? "" : plan.toString();
            if (dashboard == null || !data.equals(dashboardData)) {
                dashboard = DashboardView.create(this, plan);
                dashboardData = data;
            }
            content.addView(dashboard);
        } else if (tab == CAMERA) {
            LinearLayout body = page("Cameră");
            MaterialCardView card = ActivityUi.card(this);
            LinearLayout panel = ActivityUi.column(this);
            panel.setGravity(Gravity.CENTER);
            panel.setPadding(dp(18), dp(44), dp(18), dp(44));
            android.widget.ImageView icon = new android.widget.ImageView(this);
            icon.setImageDrawable(navIcon("faw-camera", true));
            icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            panel.addView(icon, dp(54), dp(54));
            TextView soon = ActivityUi.text(this, "În curând vei putea fotografia masa aici.", 17, false);
            soon.setGravity(Gravity.CENTER);
            soon.setPadding(0, dp(18), 0, 0);
            panel.addView(soon);
            card.addView(panel);
            body.addView(card);
        } else {
            showProfile();
        }
    }

    private LinearLayout page(String title) {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        LinearLayout body = ActivityUi.column(this);
        body.setPadding(dp(20), dp(24), dp(20), dp(24));
        TextView heading = ActivityUi.text(this, title, 30, true);
        ViewCompat.setAccessibilityHeading(heading, true);
        body.addView(heading);
        body.addView(ActivityUi.space(this, 20));
        scroll.addView(body);
        content.addView(scroll);
        return body;
    }

    private void showProfile() {
        LinearLayout body = page("Profil");
        MaterialCardView card = ActivityUi.card(this);
        LinearLayout summary = ActivityUi.column(this);
        summary.setPadding(dp(18), dp(18), dp(18), dp(18));
        summary.addView(ActivityUi.text(this, "Date personale", 20, true));
        TextView details = ActivityUi.text(this, "Se încarcă profilul…", 16, false);
        details.setTextColor(ActivityUi.MUTED);
        details.setLineSpacing(dp(4), 1f);
        details.setPadding(0, dp(10), 0, 0);
        details.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        summary.addView(details);
        card.addView(summary);
        body.addView(card);
        ActivityUi.button(this, body, "Editează profilul").setOnClickListener(v ->
                startActivity(new Intent(this, ProfileActivity.class).putExtra("editProfileOnly", true)));
        ActivityUi.section(this, body, "Planificare");
        ActivityUi.secondaryButton(this, body, "Preferințe alimentare").setOnClickListener(v ->
                startActivity(new Intent(this, FoodPreferenceActivity.class)));
        ActivityUi.secondaryButton(this, body, "Istoric planuri").setOnClickListener(v ->
                startActivity(new Intent(this, HistoryActivity.class)));
        ActivityUi.section(this, body, "Cont");
        ActivityUi.secondaryButton(this, body, "Deconectare").setOnClickListener(v -> {
            TokenStore.clear(this);
            toLogin();
        });
        int version = profileVersion;
        profileRequest = io.submit(() -> {
            try {
                JSONObject profile = ApiClient.request(this, "/api/profile", "GET", null, true);
                onProfileResult(version, () -> details.setText(profileSummary(profile)));
            } catch (ApiClient.ApiException e) {
                if (e.getStatusCode() == 401) onProfileResult(version, this::toLogin);
                else if (e.getStatusCode() == 404)
                    onProfileResult(version, () -> details.setText("Completează profilul pentru a crea primul plan."));
                else onProfileResult(version, () -> profileError(details, summary));
            } catch (Exception e) {
                onProfileResult(version, () -> profileError(details, summary));
            }
        });
    }

    private String profileSummary(JSONObject p) {
        NumberFormat number = NumberFormat.getNumberInstance(Locale.forLanguageTag("ro-RO"));
        number.setMaximumFractionDigits(1);
        String goal;
        switch (p.optString("goal")) {
            case "LOSE": goal = "Slăbire"; break;
            case "MUSCLE": goal = "Masă musculară"; break;
            case "MAINTAIN": goal = "Menținere"; break;
            case "ENDURANCE": goal = "Anduranță"; break;
            default: goal = "Nespecificat";
        }
        return p.optInt("age") + " ani  ·  " + number.format(p.optDouble("heightCm")) + " cm  ·  "
                + number.format(p.optDouble("weightKg")) + " kg\nObiectiv: " + goal + "\nProgram: "
                + p.optInt("daysPerWeek") + " zile pe săptămână × " + p.optInt("minutesPerSession") + " min";
    }

    private void profileError(TextView details, LinearLayout summary) {
        details.setText("Profilul nu a putut fi încărcat.");
        ActivityUi.secondaryButton(this, summary, "Reîncearcă").setOnClickListener(v -> showTab());
    }

    private void onProfileResult(int version, Runnable update) {
        runOnUiThread(() -> {
            if (resumed && tab == PROFILE && version == profileVersion && !isFinishing()) update.run();
        });
    }

    private void cancelProfileRequest() {
        profileVersion++;
        if (profileRequest != null) profileRequest.cancel(true);
        profileRequest = null;
    }

    private void toLogin() {
        Intent login = new Intent(this, LoginActivity.class);
        login.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(login);
        finish();
    }

    @Override protected void onPause() {
        resumed = false;
        cancelProfileRequest();
        super.onPause();
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        state.putInt(STATE_TAB, tab);
        super.onSaveInstanceState(state);
    }

    @Override protected void onDestroy() {
        io.shutdownNow();
        super.onDestroy();
    }

    private int dp(int value) { return ActivityUi.dp(this, value); }
}

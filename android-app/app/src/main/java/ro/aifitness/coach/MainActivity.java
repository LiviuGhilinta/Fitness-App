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
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AlertDialog;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.navigation.NavigationBarView;
import com.google.android.material.progressindicator.CircularProgressIndicator;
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
    private Future<?> tabRequest;
    private int tabVersion;
    private FrameLayout content;
    private BottomNavigationView navigation;
    private View dashboard;
    private String dashboardData;
    private DashboardView.State dashboardState;
    private WorkoutScheduleModel schedules;
    private LinearLayout workoutSection;
    private int tab = HOME;
    private boolean resumed;
    private boolean onboardingCheckInProgress;
    private boolean onboardingComplete;
    private ActivityResultLauncher<Intent> profileSetupLauncher;
    private ActivityResultLauncher<Intent> preferencesSetupLauncher;
    private ActivityResultLauncher<Intent> cameraLauncher;
    private CameraCaptureSession cameraSession;
    private CameraAnalysisClient cameraRequest;
    private String cameraToken;
    private boolean cameraResultVisible;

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
        Object retained = getLastCustomNonConfigurationInstance();
        if (retained instanceof CameraCaptureSession) {
            cameraSession = (CameraCaptureSession) retained;
            cameraToken = cameraSession.token;
        }
        profileSetupLauncher = registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
            if (result.getResultCode() == RESULT_OK) {
                completeSetup();
            } else {
                onboardingCheckInProgress = false;
                checkOnboarding();
            }
        });
        preferencesSetupLauncher = registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
            if (result.getResultCode() == RESULT_OK) {
                onboardingCheckInProgress = false;
                checkOnboarding();
            } else {
                onboardingCheckInProgress = false;
                checkOnboarding();
            }
        });
        cameraLauncher = registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
            Intent data = result.getData();
            CameraCaptureSession finished = cameraSession;
            cameraSession = null;
            byte[] capture = null;
            if (finished != null) {
                if (result.getResultCode() == RESULT_OK && data != null && tab == CAMERA
                        && finished.token.equals(currentToken())) {
                    capture = finished.take(data.getStringExtra(CameraCaptureSession.EXTRA_ID));
                }
                finished.close();
            }
            if (capture == null) {
                returnFromCamera();
                if (data != null && data.getBooleanExtra(CameraActivity.EXTRA_PERMISSION_DENIED, false)) {
                    com.google.android.material.snackbar.Snackbar.make(content,
                            "Permite accesul la cameră din setările aplicației pentru a fotografia.",
                            com.google.android.material.snackbar.Snackbar.LENGTH_INDEFINITE)
                            .setAction("Închide", v -> { }).show();
                }
                return;
            }
            analyzeCameraCapture(finished.token, capture);
        });
        schedules = new ViewModelProvider(this).get(WorkoutScheduleModel.class);
        workoutSection = ActivityUi.column(this);
        schedules.state().observe(this, this::showWorkouts);
        if (state != null) tab = state.getInt(STATE_TAB, HOME);
        if (tab == CAMERA && cameraSession == null) tab = HOME;
        navigation.setSelectedItemId(tab);
        navigation.setOnItemSelectedListener(item -> {
            if (item.getItemId() != tab) {
                if (tab == CAMERA) clearCamera();
                tab = item.getItemId();
                if (resumed) showTab();
            }
            return true;
        });
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override public void handleOnBackPressed() {
                if (!onboardingComplete) return;
                if (tab != HOME) navigation.setSelectedItemId(HOME);
                else finish();
            }
        });
        if (state != null) onboardingComplete = state.getBoolean("onboardingComplete", false);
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
        String current = currentToken();
        if (current == null) { toLogin(); return; }
        if (cameraToken != null && !cameraToken.equals(current)) returnFromCamera();
        resumed = true;
        if (onboardingComplete) showTab();
        else checkOnboarding();
    }

    private String currentToken() {
        try { return TokenStore.read(this); }
        catch (java.security.GeneralSecurityException e) { return null; }
    }

    private void completeSetup() {
        onboardingComplete = true;
        navigation.setVisibility(View.VISIBLE);
        if (resumed) showTab();
    }

    private void checkOnboarding() {
        if (!resumed || onboardingCheckInProgress || onboardingComplete) return;
        onboardingCheckInProgress = true;
        cancelTabRequest();
        content.removeAllViews();
        LinearLayout loading = ActivityUi.column(this);
        loading.setGravity(Gravity.CENTER);
        loading.setPadding(dp(24), dp(24), dp(24), dp(24));
        MaterialCardView card = ActivityUi.card(this);
        LinearLayout panel = ActivityUi.column(this);
        panel.setGravity(Gravity.CENTER_HORIZONTAL);
        panel.setPadding(dp(24), dp(28), dp(24), dp(28));
        CircularProgressIndicator spinner = new CircularProgressIndicator(this);
        spinner.setIndicatorColor(ActivityUi.ACCENT);
        spinner.setTrackColor(ActivityUi.SURFACE_RAISED);
        panel.addView(spinner, new LinearLayout.LayoutParams(dp(42), dp(42)));
        TextView heading = ActivityUi.text(this, "Pregătim spațiul tău", 23, true);
        heading.setGravity(Gravity.CENTER);
        heading.setPadding(0, dp(18), 0, dp(6));
        panel.addView(heading);
        TextView message = ActivityUi.text(this, "Verificăm profilul și preferințele.", 15, false);
        message.setTextColor(ActivityUi.MUTED);
        message.setGravity(Gravity.CENTER);
        panel.addView(message);
        card.addView(panel);
        loading.addView(card, new LinearLayout.LayoutParams(-1, -2));
        content.addView(loading);
        navigation.setVisibility(View.GONE);
        int requestVersion = tabVersion;
        io.execute(() -> {
            try {
                OnboardingRouter.Step step = OnboardingRouter.next(this);
                runOnUiThread(() -> {
                    if (!resumed || isFinishing() || requestVersion != tabVersion) return;
                    onboardingCheckInProgress = false;
                    switch (step) {
                        case PROFILE:
                            Intent profile = new Intent(this, ProfileActivity.class);
                            profile.putExtra(ProfileActivity.EXTRA_SETUP_ONLY, true);
                            profileSetupLauncher.launch(profile);
                            break;
                        case PREFERENCES:
                            Intent preferences = new Intent(this, FoodPreferenceActivity.class);
                            preferences.putExtra(FoodPreferenceActivity.EXTRA_AFTER_PROFILE, true);
                            preferencesSetupLauncher.launch(preferences);
                            break;
                        case PLAN:
                            Intent initialPlan = new Intent(this, ProfileActivity.class);
                            initialPlan.putExtra(ProfileActivity.EXTRA_SETUP_ONLY, true);
                            initialPlan.putExtra(ProfileActivity.EXTRA_GENERATE_ONLY, true);
                            profileSetupLauncher.launch(initialPlan);
                            break;
                        case HOME:
                            completeSetup();
                            break;
                    }
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    if (!resumed || isFinishing() || requestVersion != tabVersion) return;
                    onboardingCheckInProgress = false;
                    showOnboardingError(e.getMessage());
                });
            }
        });
    }

    private void showOnboardingError(String message) {
        content.removeAllViews();
        LinearLayout error = ActivityUi.column(this);
        error.setGravity(Gravity.CENTER_VERTICAL);
        error.setPadding(dp(24), dp(24), dp(24), dp(24));
        MaterialCardView card = ActivityUi.card(this);
        LinearLayout panel = ActivityUi.column(this);
        panel.setPadding(dp(20), dp(20), dp(20), dp(20));
        panel.addView(ActivityUi.text(this, "Nu am putut verifica configurarea", 23, true));
        TextView detail = ActivityUi.text(this,
                message == null || message.isBlank() ? "Verifică conexiunea și încearcă din nou." : message, 16, false);
        detail.setTextColor(ActivityUi.MUTED);
        detail.setPadding(0, dp(10), 0, dp(8));
        panel.addView(detail);
        ActivityUi.button(this, panel, "Reîncearcă").setOnClickListener(v -> checkOnboarding());
        card.addView(panel);
        error.addView(card, new LinearLayout.LayoutParams(-1, -2));
        content.addView(error);
    }

    private void showTab() {
        if (tab == CAMERA && (cameraSession != null || cameraRequest != null || cameraResultVisible)) return;
        cancelTabRequest();
        content.removeAllViews();
        if (tab == HOME) {
            showHome();
        } else if (tab == CAMERA) {
            showBodyCompositionChoices();
        } else {
            showProfile();
        }
    }

    private void launchCamera() {
        if (cameraSession != null || cameraRequest != null) return;
        cameraToken = currentToken();
        if (cameraToken == null) { toLogin(); return; }
        cameraResultVisible = false;
        cameraSession = CameraCaptureSession.begin(cameraToken);
        cameraLauncher.launch(new Intent(this, CameraActivity.class)
                .putExtra(CameraCaptureSession.EXTRA_ID, cameraSession.id));
    }

    private void showBodyCompositionChoices() {
        new AlertDialog.Builder(this)
                .setTitle("Alege metoda")
                .setItems(new String[]{"Măsurători cu ruleta · recomandat", "Din fotografie · experimental"}, (dialog, which) -> {
                    if (which == 0) showNavyForm(); else launchCamera();
                }).setNegativeButton("Anulează", (dialog, which) -> returnFromCamera()).show();
    }

    private void showNavyForm() {
        content.removeAllViews();
        LinearLayout body = page("Măsurători cu ruleta");
        MaterialCardView card = ActivityUi.card(this);
        LinearLayout panel = ActivityUi.column(this);
        panel.setPadding(dp(18), dp(18), dp(18), dp(18));
        TextView hint = ActivityUi.text(this, "Introdu măsurătorile în centimetri, cu ruleta lipită de corp fără să strângă. Formula depinde de sexul din profil.", 14, false);
        hint.setTextColor(ActivityUi.MUTED);
        panel.addView(hint);
        com.google.android.material.textfield.TextInputEditText waist = ActivityUi.field(this, panel, "Talie", "cm", android.text.InputType.TYPE_CLASS_NUMBER | android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL);
        com.google.android.material.textfield.TextInputEditText neck = ActivityUi.field(this, panel, "Gât", "cm", android.text.InputType.TYPE_CLASS_NUMBER | android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL);
        com.google.android.material.textfield.TextInputEditText hip = ActivityUi.field(this, panel, "Șolduri (pentru profil feminin)", "cm", android.text.InputType.TYPE_CLASS_NUMBER | android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL);
        ActivityUi.button(this, panel, "Calculează clasificarea").setOnClickListener(v -> submitNavy(waist, neck, hip));
        ActivityUi.secondaryButton(this, panel, "Înapoi la metode").setOnClickListener(v -> showBodyCompositionChoices());
        card.addView(panel);
        body.addView(card);
    }

    private void submitNavy(com.google.android.material.textfield.TextInputEditText waist, com.google.android.material.textfield.TextInputEditText neck, com.google.android.material.textfield.TextInputEditText hip) {
        try {
            JSONObject body = new JSONObject().put("waistCm", number(waist)).put("neckCm", number(neck));
            String hipValue = hip.getText() == null ? "" : hip.getText().toString().trim();
            if (!hipValue.isEmpty()) body.put("hipCm", Double.parseDouble(hipValue));
            String token = currentToken();
            if (token == null) { toLogin(); return; }
            content.removeAllViews();
            LinearLayout loading = page("Măsurători cu ruleta");
            loading.addView(ActivityUi.text(this, "Se calculează clasificarea…", 16, true));
            io.submit(() -> {
                CameraAnalysisClient.Estimate result = null; Exception failure = null;
                try { result = CameraAnalysisClient.Estimate.fromJson(ApiClient.request(this, "/api/body-composition/navy", "POST", body, true)); }
                catch (Exception e) { failure = e; }
                CameraAnalysisClient.Estimate finalResult=result; Exception finalFailure=failure;
                runOnUiThread(() -> { if (isFinishing() || isDestroyed() || tab != CAMERA) return; if (finalFailure == null) showCameraEstimate(finalResult); else showCameraError(finalFailure); });
            });
        } catch (Exception e) {
            new AlertDialog.Builder(this).setTitle("Verifică valorile").setMessage("Completează măsurătorile cu numere valide, în centimetri.").setPositiveButton("Am înțeles", null).show();
        }
    }

    private double number(com.google.android.material.textfield.TextInputEditText input) {
        if (input.getText() == null) throw new NumberFormatException();
        return Double.parseDouble(input.getText().toString().trim());
    }

    private void returnFromCamera() {
        navigation.setSelectedItemId(HOME);
    }

    private void clearCamera() {
        if (cameraSession != null) cameraSession.close();
        if (cameraRequest != null) cameraRequest.cancel();
        cameraSession = null;
        cameraRequest = null;
        cameraToken = null;
        cameraResultVisible = false;
    }

    private void analyzeCameraCapture(String token, byte[] capture) {
        CameraAnalysisClient request = new CameraAnalysisClient();
        cameraRequest = request;
        showCameraLoading();
        new Thread(() -> {
            CameraAnalysisClient.Estimate estimate = null;
            Exception failure = null;
            try {
                estimate = request.estimate(getApplicationContext(), token, capture);
            } catch (Exception e) {
                failure = e;
            } finally {
                java.util.Arrays.fill(capture, (byte) 0);
            }
            CameraAnalysisClient.Estimate result = estimate;
            Exception error = failure;
            runOnUiThread(() -> {
                if (request != cameraRequest || tab != CAMERA || isFinishing() || isDestroyed()) return;
                cameraRequest = null;
                String current = currentToken();
                if (current == null) { toLogin(); return; }
                if (!token.equals(current)) { returnFromCamera(); return; }
                if (error == null) showCameraEstimate(result);
                else showCameraError(error);
            });
        }, "CameraAnalysis").start();
    }

    private void showCameraLoading() {
        content.removeAllViews();
        LinearLayout body = page("Analiză corporală");
        MaterialCardView card = ActivityUi.card(this);
        LinearLayout panel = ActivityUi.column(this);
        panel.setGravity(Gravity.CENTER_HORIZONTAL);
        panel.setPadding(dp(22), dp(28), dp(22), dp(28));
        CircularProgressIndicator spinner = new CircularProgressIndicator(this);
        spinner.setIndicatorColor(ActivityUi.ACCENT);
        spinner.setTrackColor(ActivityUi.SURFACE_RAISED);
        panel.addView(spinner, new LinearLayout.LayoutParams(dp(42), dp(42)));
        TextView message = ActivityUi.text(this, "Se analizează fotografia…", 17, true);
        message.setGravity(Gravity.CENTER);
        message.setPadding(0, dp(18), 0, dp(6));
        panel.addView(message);
        TextView privacy = ActivityUi.text(this, "Imaginea este folosită temporar și nu se salvează în cont.", 14, false);
        privacy.setTextColor(ActivityUi.MUTED);
        privacy.setGravity(Gravity.CENTER);
        panel.addView(privacy);
        card.addView(panel);
        body.addView(card);
    }

    private void showCameraEstimate(CameraAnalysisClient.Estimate estimate) {
        cameraResultVisible = true;
        content.removeAllViews();
        LinearLayout body = page("Analiză corporală");
        MaterialCardView card = ActivityUi.card(this);
        LinearLayout panel = ActivityUi.column(this);
        panel.setGravity(Gravity.CENTER_HORIZONTAL);
        panel.setPadding(dp(22), dp(24), dp(22), dp(24));
        TextView eyebrow = ActivityUi.text(this, "CLASIFICARE ORIENTATIVĂ", 12, true);
        eyebrow.setTextColor(ActivityUi.ACCENT);
        eyebrow.setLetterSpacing(.08f);
        panel.addView(eyebrow);
        String categoryText = estimate.categories.size() == 1 ? estimate.categories.get(0)
                : "Intervalul se suprapune: " + String.join(" și ", estimate.categories);
        TextView category = ActivityUi.text(this, categoryText, 22, true);
        category.setTextColor(ActivityUi.ACCENT);
        category.setGravity(Gravity.CENTER);
        category.setPadding(0, dp(12), 0, 0);
        panel.addView(category);
        TextView certainty = ActivityUi.text(this, "Încredere: " + estimate.confidenceLabel, 14, false);
        certainty.setTextColor(ActivityUi.MUTED);
        certainty.setPadding(0, dp(8), 0, 0);
        panel.addView(certainty);
        card.addView(panel);
        body.addView(card);

        ActivityUi.section(this, body, "DE REȚINUT");
        for (String limitation : estimate.limitations) {
            TextView note = ActivityUi.text(this, "•  " + limitation, 14, false);
            note.setTextColor(ActivityUi.MUTED);
            note.setLineSpacing(dp(3), 1f);
            note.setPadding(dp(4), dp(4), dp(4), dp(8));
            body.addView(note);
        }
        ActivityUi.button(this, body, estimate.method.contains("NAVY") ? "Măsoară din nou" : "Fotografiază din nou").setOnClickListener(v -> { if (estimate.method.contains("NAVY")) showNavyForm(); else launchCamera(); });
        ActivityUi.secondaryButton(this, body, "Înapoi la Acasă").setOnClickListener(v -> returnFromCamera());
    }

    private void showCameraError(Exception error) {
        cameraResultVisible = true;
        content.removeAllViews();
        LinearLayout body = page("Analiză corporală");
        MaterialCardView card = ActivityUi.card(this);
        LinearLayout panel = ActivityUi.column(this);
        panel.setPadding(dp(20), dp(20), dp(20), dp(20));
        boolean retake = error instanceof ApiClient.ApiException && ((ApiClient.ApiException)error).getStatusCode() == 422;
        panel.addView(ActivityUi.text(this, retake ? "Refă fotografia" : "Analiza nu este disponibilă", 22, true));
        TextView message = ActivityUi.text(this,
                error.getMessage() == null ? "Încearcă din nou mai târziu." : error.getMessage(), 15, false);
        message.setTextColor(ActivityUi.MUTED);
        message.setPadding(0, dp(10), 0, dp(8));
        panel.addView(message);
        ActivityUi.button(this, panel, "Fotografiază din nou").setOnClickListener(v -> launchCamera());
        ActivityUi.secondaryButton(this, panel, "Înapoi la Acasă").setOnClickListener(v -> returnFromCamera());
        card.addView(panel);
        body.addView(card);
    }

    private void showHome() {
        String owner = LatestPlanStore.account(this);
        if (owner == null) { toLogin(); return; }
        schedules.load(owner, false);
        JSONObject cached = LatestPlanStore.read(this);
        renderHome(cached, cached == null ? DashboardView.State.LOADING : DashboardView.State.READY);
        int version = tabVersion;
        tabRequest = io.submit(() -> {
            try {
                JSONObject plan = LatestPlanStore.refresh(this, owner);
                onTabResult(version, () -> {
                    if (owner.equals(LatestPlanStore.account(this))) renderHome(plan, DashboardView.State.READY);
                });
            } catch (java.io.IOException e) {
                onTabResult(version, () -> {
                    String current = LatestPlanStore.account(this);
                    if (current == null) toLogin();
                    else if (owner.equals(current)) renderHome(LatestPlanStore.read(this), DashboardView.State.ERROR);
                });
            }
        });
    }

    private void renderHome(JSONObject plan, DashboardView.State state) {
        String data = plan == null ? "" : plan.toString();
        if (dashboard == null || !data.equals(dashboardData) || state != dashboardState) {
            content.removeAllViews();
            dashboard = DashboardView.create(this, plan, state, this::showTab, workoutSection);
            dashboardData = data;
            dashboardState = state;
        }
        if (dashboard.getParent() == null) content.addView(dashboard);
    }

    private void showWorkouts(WorkoutScheduleModel.State state) {
        workoutSection.removeAllViews();
        if (!state.owner().equals(LatestPlanStore.account(this))) return;
        JSONObject plan = state.plan();
        if (plan != null) {
            org.json.JSONArray weeks = plan.optJSONArray("weeks");
            for (int i = 0; weeks != null && i < weeks.length(); i++) {
                JSONObject week = weeks.optJSONObject(i);
                if (week == null) continue;
                WorkoutActivity.navigationCard(this, workoutSection, "Săptămâna " + week.optInt("week"),
                        week.optString("style"), () -> startActivity(new Intent(this, WorkoutActivity.class)
                                .putExtra("week", week.toString()).putExtra("owner", state.owner())
                                .putExtra("level", plan.optString("level"))
                                .putExtra("bmiCategory", plan.optString("bmiCategory"))));
            }
        }
        if (state.loading()) {
            workoutSection.addView(ActivityUi.text(this, state.generating() ? "Se generează antrenamentele…"
                    : "Se încarcă programul de antrenament…", 15, false));
        } else if (state.error() != null) {
            workoutSection.addView(ActivityUi.text(this, state.error(), 15, false));
            if (state.missingProfile())
                ActivityUi.button(this, workoutSection, "Completează profilul").setOnClickListener(v ->
                        startActivity(new Intent(this, ProfileActivity.class).putExtra("editProfileOnly", true)));
            else ActivityUi.secondaryButton(this, workoutSection, "Reîncearcă").setOnClickListener(v ->
                    schedules.load(state.owner(), state.generating()));
        } else if (plan == null) {
            workoutSection.addView(ActivityUi.text(this, "Creează un program pe baza profilului tău.", 15, false));
            ActivityUi.button(this, workoutSection, "Generează antrenamentele").setOnClickListener(v ->
                    schedules.load(state.owner(), true));
        } else {
            ActivityUi.secondaryButton(this, workoutSection, "Generează un program nou").setOnClickListener(v ->
                    schedules.load(state.owner(), true));
        }
    }

    private LinearLayout page(String title) {
        ScrollView scroll = ActivityUi.pageScroll(this);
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
        int version = tabVersion;
        tabRequest = io.submit(() -> {
            try {
                JSONObject profile = ApiClient.request(this, "/api/profile", "GET", null, true);
                onTabResult(version, () -> details.setText(profileSummary(profile)));
            } catch (ApiClient.ApiException e) {
                if (e.getStatusCode() == 401) onTabResult(version, this::toLogin);
                else if (e.getStatusCode() == 404)
                    onTabResult(version, () -> details.setText("Completează profilul pentru a crea primul plan."));
                else onTabResult(version, () -> profileError(details, summary));
            } catch (Exception e) {
                onTabResult(version, () -> profileError(details, summary));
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

    private void onTabResult(int version, Runnable update) {
        runOnUiThread(() -> {
            if (resumed && version == tabVersion && !isFinishing()) update.run();
        });
    }

    private void cancelTabRequest() {
        tabVersion++;
        if (tabRequest != null) tabRequest.cancel(true);
        tabRequest = null;
    }

    private void toLogin() {
        Intent login = new Intent(this, LoginActivity.class);
        login.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(login);
        finish();
    }

    @Override protected void onPause() {
        resumed = false;
        onboardingCheckInProgress = false;
        cancelTabRequest();
        super.onPause();
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        state.putInt(STATE_TAB, tab);
        state.putBoolean("onboardingComplete", onboardingComplete);
        super.onSaveInstanceState(state);
    }

    @Override protected void onDestroy() {
        if (isChangingConfigurations()) cameraSession = null; // Transferred by onRetainCustomNonConfigurationInstance.
        clearCamera();
        io.shutdownNow();
        super.onDestroy();
    }

    @Override public Object onRetainCustomNonConfigurationInstance() { return cameraSession; }

    private int dp(int value) { return ActivityUi.dp(this, value); }
}

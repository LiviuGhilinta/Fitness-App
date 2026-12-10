package ro.aifitness.coach;

import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.CheckBox;

import androidx.appcompat.app.AppCompatActivity;
import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.google.android.material.slider.Slider;
import com.google.android.material.textfield.TextInputEditText;

import org.json.JSONObject;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class ProfileActivity extends AppCompatActivity {
    static final String EXTRA_SETUP_ONLY = "setupOnly";
    static final String EXTRA_GENERATE_ONLY = "generateOnly";
    private static final String[] STEP_TITLES = {"Vârsta ta", "Sex", "Date corporale", "Nivelul de activitate", "Obiectivul tău", "Programul tău", "Echipamentul disponibil", "Preferințe alimentare", "Limitări și alergii"};
    private static final String[] STEP_SUBTITLES = {
            "Ne ajută să estimăm un punct de pornire potrivit.", "Alege opțiunea folosită pentru calculele profilului.",
            "Valorile sunt folosite pentru estimările planului.", "Cum arată mișcarea într-o săptămână obișnuită?",
            "Alege direcția pe care vrei să o urmezi.", "Stabilim un ritm care se potrivește programului tău.",
            "Vom adapta antrenamentele la ce ai la îndemână.", "Planul alimentar va ține cont de preferința ta.",
            "Menționează ce ar trebui să evităm. Poți lăsa gol dacă nu ai."};

    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private final String[] values = {"", "", "", "", "", "", "", "", ""};
    private String weightKg = "";
    private int step = 0;
    private int days = 3;
    private int minutes = 45;
    private int periodDays = 1;
    private boolean loading = false;
    private ScrollView scroll;
    private int displayedStep = -1;
    private FrameLayout pageRoot;
    private LinearLayout shell, content;
    private ActivityUi.GenerationPanel generationPanel;
    private PlanGenerationClient.Call generationCall;
    private ActivityResultLauncher<Intent> preferenceLauncher;
    private JSONObject pendingProfile;
    private boolean editProfileOnly;
    private boolean setupOnly;
    private boolean generateOnly;
    private LinearProgressIndicator progress;
    private TextView stepCounter, title, subtitle, status;
    private MaterialButton backButton, nextButton;
    private Slider ageSlider;
    private TextView ageValue;
    private TextInputEditText heightInput, weightInput, limitationsInput;
    private TextInputEditText targetWeightInput, targetWeeksInput;
    private CheckBox pregnancyCheck, conditionCheck, eatingHistoryCheck;
    private String targetWeight = "", targetWeeks = "";
    private boolean pregnancyOrNursing, medicalCondition, eatingDisorderHistory;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        editProfileOnly = getIntent().getBooleanExtra("editProfileOnly", false);
        setupOnly = getIntent().getBooleanExtra(EXTRA_SETUP_ONLY, false);
        generateOnly = getIntent().getBooleanExtra(EXTRA_GENERATE_ONLY, false);
        preferenceLauncher = registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
            if (result.getResultCode() == RESULT_OK && pendingProfile != null) {
                startPlanGeneration(pendingProfile);
            } else {
                loading = false;
                status.setText("Completează preferințele alimentare înainte de a genera planul.");
                nextButton.setEnabled(true);
                backButton.setEnabled(true);
            }
        });
        buildShell();
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override public void handleOnBackPressed() {
                if (loading) return;
                if (step > 0) { saveCurrent(); step--; renderStep(); }
                else finish();
            }
        });
        if (state != null && state.containsKey("profileValues")) {
            String[] saved = state.getStringArray("profileValues");
            System.arraycopy(saved, 0, values, 0, values.length);
            step = state.getInt("step");
            weightKg = state.getString("weight", "");
            days = state.getInt("days");
            minutes = state.getInt("minutes");
            periodDays = state.getInt("period");
            targetWeight=state.getString("targetWeight","");targetWeeks=state.getString("targetWeeks","");
            pregnancyOrNursing=state.getBoolean("pregnancy");medicalCondition=state.getBoolean("condition");eatingDisorderHistory=state.getBoolean("eatingHistory");
            if (state.getBoolean("awaitingPreferences")) {
                try { pendingProfile = profile(); } catch (Exception ignored) { }
            }
        } else if (!generateOnly) loadProfile();
        renderStep();
        if (generateOnly) generateInitialPlan();
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        saveCurrent();
        state.putStringArray("profileValues", values.clone());
        state.putInt("step", step);
        state.putString("weight", weightKg);
        state.putInt("days", days);
        state.putInt("minutes", minutes);
        state.putInt("period", periodDays);
        state.putBoolean("awaitingPreferences", pendingProfile != null);
        state.putString("targetWeight",targetWeight);state.putString("targetWeeks",targetWeeks);
        state.putBoolean("pregnancy",pregnancyOrNursing);state.putBoolean("condition",medicalCondition);state.putBoolean("eatingHistory",eatingDisorderHistory);
    }

    private void buildShell() {
        shell = ActivityUi.column(this);
        shell.setBackgroundColor(ActivityUi.BG);
        shell.setPadding(ActivityUi.dp(this, 22), ActivityUi.dp(this, 18), ActivityUi.dp(this, 22), ActivityUi.dp(this, 12));
        pageRoot = new FrameLayout(this);
        pageRoot.setBackgroundColor(ActivityUi.BG);
        scroll = ActivityUi.pageScroll(this);
        scroll.addView(shell);
        pageRoot.addView(scroll, new FrameLayout.LayoutParams(-1, -1));
        generationPanel = ActivityUi.generationPanel(this);
        pageRoot.addView(generationPanel.getView(), new FrameLayout.LayoutParams(-1, -1));
        ActivityUi.installPage(this, pageRoot);

        LinearLayout top = ActivityUi.row(this);
        stepCounter = ActivityUi.text(this, "", 13, true);
        stepCounter.setTextColor(ActivityUi.MUTED);
        top.addView(stepCounter, new LinearLayout.LayoutParams(0, -2, 1));
        shell.addView(top);

        progress = new LinearProgressIndicator(this);
        progress.setTrackColor(ActivityUi.SURFACE_RAISED);
        progress.setIndicatorColor(ActivityUi.ACCENT);
        progress.setTrackThickness(ActivityUi.dp(this, 4));
        LinearLayout.LayoutParams pp = new LinearLayout.LayoutParams(-1, ActivityUi.dp(this, 4));
        pp.topMargin = ActivityUi.dp(this, 10);
        pp.bottomMargin = ActivityUi.dp(this, 24);
        shell.addView(progress, pp);

        title = ActivityUi.text(this, "", 29, true);
        shell.addView(title);
        subtitle = ActivityUi.text(this, "", 15, false);
        subtitle.setTextColor(ActivityUi.MUTED);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-1, -2);
        sp.topMargin = ActivityUi.dp(this, 8);
        sp.bottomMargin = ActivityUi.dp(this, 14);
        shell.addView(subtitle, sp);

        content = ActivityUi.column(this);
        shell.addView(content);

        status = ActivityUi.text(this, "", 13, false);
        status.setTextColor(ActivityUi.MUTED);
        shell.addView(status);
        LinearLayout nav = ActivityUi.row(this);
        backButton = ActivityUi.secondaryButton(this, nav, "Înapoi");
        nextButton = ActivityUi.button(this, nav, "Continuă");
        ActivityUi.arrangeActions(this, nav, backButton, nextButton);
        shell.addView(nav);
        backButton.setOnClickListener(v -> { if (step > 0) { saveCurrent(); step--; renderStep(); } else finish(); });
        nextButton.setOnClickListener(v -> advance());
    }

    private void renderStep() {
        if (displayedStep != step) scroll.scrollTo(0, 0);
        displayedStep = step;
        title.setText(STEP_TITLES[step]);
        subtitle.setText(STEP_SUBTITLES[step]);
        stepCounter.setText("PASUL " + (step + 1) + " DIN " + STEP_TITLES.length);
        progress.setProgressCompat((step + 1) * 100 / STEP_TITLES.length, true);
        backButton.setVisibility(View.VISIBLE);
        nextButton.setText(step == STEP_TITLES.length - 1
                ? (editProfileOnly ? "Salvează profilul" : setupOnly ? "Continuă" : "Generează planul")
                : "Continuă");
        content.removeAllViews();
        switch (step) {
            case 0 -> renderAge();
            case 1 -> renderChoice(1, new Option[]{new Option("faw-venus", "Femeie", "", "F"), new Option("faw-mars", "Bărbat", "", "M")});
            case 2 -> renderDimensions();
            case 3 -> renderChoice(3, new Option[]{new Option("faw-chair", "Sedentar", "Mișcare ocazională sau muncă la birou", "SEDENTARY"), new Option("faw-walking", "Moderat", "Mișcare ușoară de câteva ori pe săptămână", "MODERATE"), new Option("faw-running", "Activ", "Antrenamente sau multă mișcare în majoritatea zilelor", "ACTIVE")});
            case 4 -> renderChoice(4, new Option[]{new Option("faw-arrow-down", "Slăbire", "Progres treptat și sustenabil", "LOSE"), new Option("faw-dumbbell", "Masă musculară", "Forță și creștere musculară", "MUSCLE"), new Option("faw-bullseye", "Menținere", "Energie și obiceiuri echilibrate", "MAINTAIN"), new Option("faw-running", "Anduranță", "Rezistență pentru efort de durată", "ENDURANCE")});
            case 5 -> renderSchedule();
            case 6 -> renderChoice(6, new Option[]{new Option("faw-home", "Fără echipament", "Antrenamente cu greutatea corpului", "BODYWEIGHT"), new Option("faw-dumbbell", "Ganterele de acasă", "Echipament simplu pentru acasă", "HOME_DUMBBELLS"), new Option("faw-building", "Sală completă", "Acces la aparate și greutăți", "GYM")});
            case 7 -> renderChoice(7, new Option[]{new Option("faw-utensils", "Fără restricții", "Mănânc de toate", "NONE"), new Option("faw-leaf", "Vegetarian", "Fără carne și pește", "VEGETARIAN"), new Option("faw-seedling", "Vegan", "Doar alimente vegetale", "VEGAN"), new Option("faw-bread-slice", "Fără gluten", "Evit glutenul", "GLUTEN_FREE"), new Option("faw-cheese", "Fără lactate", "Evit lactatele", "DAIRY_FREE")});
            case 8 -> renderLimitations();
        }
    }

    private void renderAge() {
        ActivityUi.section(this, content, "VÂRSTA (18–80 ANI)");
        int initialAge = 28;
        try {
            int storedAge = Integer.parseInt(values[0]);
            if (storedAge >= 18 && storedAge <= 80) initialAge = storedAge;
        } catch (Exception ignored) { }
        values[0] = String.valueOf(initialAge);

        MaterialCardView card = ActivityUi.card(this);
        LinearLayout body = ActivityUi.column(this);
        body.setPadding(ActivityUi.dp(this, 20), ActivityUi.dp(this, 20), ActivityUi.dp(this, 20), ActivityUi.dp(this, 20));
        TextView label = ActivityUi.text(this, "Vârsta selectată", 14, true);
        label.setTextColor(ActivityUi.MUTED);
        body.addView(label);
        ageValue = ActivityUi.text(this, initialAge + " ani", 34, true);
        ageValue.setTextColor(ActivityUi.ACCENT);
        ageValue.setPadding(0, ActivityUi.dp(this, 5), 0, ActivityUi.dp(this, 5));
        ageValue.setContentDescription("Vârsta selectată: " + initialAge + " ani");
        body.addView(ageValue);

        ageSlider = new Slider(this);
        ageSlider.setValueFrom(18f);
        ageSlider.setValueTo(80f);
        ageSlider.setStepSize(1f);
        ageSlider.setValue(initialAge);
        ageSlider.setTrackActiveTintList(android.content.res.ColorStateList.valueOf(ActivityUi.ACCENT));
        ageSlider.setTrackInactiveTintList(android.content.res.ColorStateList.valueOf(ActivityUi.BORDER));
        ageSlider.setThumbTintList(android.content.res.ColorStateList.valueOf(ActivityUi.ACCENT));
        ageSlider.setHaloTintList(android.content.res.ColorStateList.valueOf(0x33BEF264));
        ageSlider.setContentDescription("Selectează vârsta între 18 și 80 de ani");
        ageSlider.addOnChangeListener((slider, value, fromUser) -> {
            int selectedAge = Math.round(value);
            values[0] = String.valueOf(selectedAge);
            ageValue.setText(selectedAge + " ani");
            ageValue.setContentDescription("Vârsta selectată: " + selectedAge + " ani");
            status.setText("");
        });
        LinearLayout.LayoutParams sliderParams = new LinearLayout.LayoutParams(-1, ActivityUi.dp(this, 56));
        sliderParams.topMargin = ActivityUi.dp(this, 14);
        body.addView(ageSlider, sliderParams);
        LinearLayout rangeLabels = ActivityUi.row(this);
        TextView min = ActivityUi.text(this, "18 ani", 12, false);
        min.setTextColor(ActivityUi.MUTED);
        TextView max = ActivityUi.text(this, "80 ani", 12, false);
        max.setTextColor(ActivityUi.MUTED);
        rangeLabels.addView(min, new LinearLayout.LayoutParams(0, -2, 1));
        max.setGravity(Gravity.END);
        rangeLabels.addView(max);
        body.addView(rangeLabels);
        card.addView(body);
        LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(-1, -2);
        content.addView(card, cardParams);
        ActivityUi.section(this, content, "ALEGEM UN PLAN POTRIVIT ETAPEI TALE");
        addInfoCard("faw-user", "Adult", "Planuri adaptate adulților 18+");
    }

    private void renderDimensions() {
        ActivityUi.section(this, content, "ÎNĂLȚIME");
        heightInput = ActivityUi.field(this, content, "Înălțime (cm)", "De exemplu, 172", InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        heightInput.setText(values[2]);
        ActivityUi.section(this, content, "GREUTATE");
        weightInput = ActivityUi.field(this, content, "Greutate (kg)", "De exemplu, 68", InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        weightInput.setText(weightKg);
    }

    private void renderChoice(int index, Option[] options) {
        for (Option option : options) {
            MaterialCardView card = ActivityUi.choice(this, option.icon, option.label, option.detail, option.value.equals(values[index]));
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
            p.bottomMargin = ActivityUi.dp(this, 10);
            content.addView(card, p);
            card.setOnClickListener(v -> {
                values[index] = option.value;
                if (index == 1 && "M".equals(option.value)) pregnancyOrNursing = false;
                status.setText("");
                renderStep();
            });
        }
    }

    private void renderSchedule() {
        ActivityUi.section(this, content, "ZILE PE SĂPTĂMÂNĂ");
        addCounter("Zile de antrenament", "Alege un ritm realist pentru tine", days, 2, 7, true);
        ActivityUi.section(this, content, "DURATA UNEI ȘEDINȚE");
        addCounter("Minute per antrenament", "Timpul include încălzirea și revenirea", minutes, 20, 120, false);
        ActivityUi.section(this, content, "DURATA PLANULUI ALIMENTAR");
        TextView help = ActivityUi.text(this, "Poți alege un exemplu pentru o zi sau un plan complet pentru o săptămână.", 13, false);
        help.setTextColor(ActivityUi.MUTED);
        content.addView(help);
        addPeriodChoice(1, "faw-calendar-day", "O zi", "Meniu complet pentru o zi");
        addPeriodChoice(7, "faw-calendar-week", "Șapte zile", "Meniu pentru întreaga săptămână");
    }

    private void addPeriodChoice(int value, String icon, String titleText, String detail) {
        MaterialCardView card = ActivityUi.choice(this, icon, titleText, detail, periodDays == value);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = ActivityUi.dp(this, 10);
        content.addView(card, p);
        card.setOnClickListener(v -> { periodDays = value; status.setText(""); renderStep(); });
    }

    private void addCounter(String label, String hint, int current, int min, int max, boolean dayCounter) {
        MaterialCardView card = ActivityUi.card(this);
        LinearLayout outer = ActivityUi.column(this);
        outer.setPadding(ActivityUi.dp(this, 16), ActivityUi.dp(this, 14), ActivityUi.dp(this, 16), ActivityUi.dp(this, 14));
        outer.addView(ActivityUi.text(this, label, 16, true));
        TextView h = ActivityUi.text(this, hint, 13, false);
        h.setTextColor(ActivityUi.MUTED);
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(-1, -2);
        hp.topMargin = ActivityUi.dp(this, 4);
        outer.addView(h, hp);
        LinearLayout control = ActivityUi.row(this);
        control.setGravity(Gravity.CENTER);
        MaterialButton minus = ActivityUi.secondaryButton(this, control, "−");
        TextView value = ActivityUi.text(this, formatCounter(current, dayCounter), 22, true);
        value.setGravity(Gravity.CENTER);
        value.setTextColor(ActivityUi.ACCENT);
        MaterialButton plus = ActivityUi.secondaryButton(this, control, "+");
        minus.setPadding(0, 0, 0, 0);
        plus.setPadding(0, 0, 0, 0);
        LinearLayout.LayoutParams b = new LinearLayout.LayoutParams(ActivityUi.dp(this, 52), -2);
        control.removeView(minus); control.removeView(plus);
        control.addView(minus, b);
        control.addView(value, new LinearLayout.LayoutParams(0, -2, 1));
        control.addView(plus, b);
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(-1, -2);
        cp.topMargin = ActivityUi.dp(this, 12);
        outer.addView(control, cp);
        card.addView(outer);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.bottomMargin = ActivityUi.dp(this, 12);
        content.addView(card, p);
        minus.setOnClickListener(v -> { int n = (dayCounter ? days : minutes) - (dayCounter ? 1 : 10); n = Math.max(min, n); setCounter(n, dayCounter); });
        plus.setOnClickListener(v -> { int n = (dayCounter ? days : minutes) + (dayCounter ? 1 : 10); n = Math.min(max, n); setCounter(n, dayCounter); });
    }

    private String formatCounter(int value, boolean daysCounter) { return daysCounter ? value + (value == 1 ? " zi" : " zile") : value + " min"; }
    private void setCounter(int value, boolean dayCounter) { if (dayCounter) days = value; else minutes = value; renderStep(); }

    private void renderLimitations() {
        ActivityUi.section(this, content, "OPȚIONAL");
        targetWeightInput = ActivityUi.field(this, content, "Greutate-țintă (kg)", "De exemplu, 70", InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        targetWeightInput.setText(targetWeight);
        targetWeeksInput = ActivityUi.field(this, content, "Termen (săptămâni)", "De exemplu, 12", InputType.TYPE_CLASS_NUMBER);
        targetWeeksInput.setText(targetWeeks);
        limitationsInput = ActivityUi.field(this, content, "Alergii, accidentări sau alte limitări", "Ex.: alergie la arahide, durere de genunchi", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        limitationsInput.setMinLines(4);
        limitationsInput.setGravity(Gravity.TOP | Gravity.START);
        limitationsInput.setText(values[8]);
        ActivityUi.section(this, content, "ÎNTREBĂRI DE SIGURANȚĂ ALIMENTARĂ");
        pregnancyCheck = null;
        if ("F".equals(values[1])) {
            pregnancyCheck = safetyCheck("Sunt însărcinată sau alăptez", pregnancyOrNursing);
        } else {
            pregnancyOrNursing = false;
        }
        conditionCheck = safetyCheck("Am o afecțiune medicală diagnosticată", medicalCondition);
        eatingHistoryCheck = safetyCheck("Am avut tulburări de alimentație", eatingDisorderHistory);
        TextView safety = ActivityUi.text(this, "Dacă bifezi o opțiune, aplicația nu va genera un plan alimentar automat și îți va recomanda să discuți cu un specialist. Nu este sfat medical.", 13, false);
        safety.setTextColor(ActivityUi.MUTED);content.addView(safety);
        addInfoCard("faw-heart", "Poți reveni oricând", "Profilul se poate actualiza înainte de generarea unui plan nou.");
    }

    private CheckBox safetyCheck(String label, boolean checked) {
        CheckBox box = new CheckBox(this);box.setText(label);box.setTextColor(ActivityUi.TEXT);box.setButtonTintList(android.content.res.ColorStateList.valueOf(ActivityUi.ACCENT));box.setChecked(checked);
        content.addView(box);return box;
    }

    private void addInfoCard(String icon, String title, String detail) {
        MaterialCardView card = ActivityUi.choice(this, icon, title, detail, false);
        card.setClickable(false);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = ActivityUi.dp(this, 10);
        content.addView(card, p);
    }

    private void saveCurrent() {
        if (step == 0 && ageSlider != null) values[0] = String.valueOf(Math.round(ageSlider.getValue()));
        if (step == 2) { if (heightInput != null) values[2] = value(heightInput); if (weightInput != null) weightKg = value(weightInput); }
        if (step == 8 && limitationsInput != null) values[8] = value(limitationsInput);
        if (step == 8) {if(targetWeightInput!=null)targetWeight=value(targetWeightInput);if(targetWeeksInput!=null)targetWeeks=value(targetWeeksInput);if(pregnancyCheck!=null)pregnancyOrNursing=pregnancyCheck.isChecked();if(conditionCheck!=null)medicalCondition=conditionCheck.isChecked();if(eatingHistoryCheck!=null)eatingDisorderHistory=eatingHistoryCheck.isChecked();}
    }

    private void advance() {
        saveCurrent();
        if (step == 0 && !numberInRange(values[0], 18, 80)) { status.setText("Introdu o vârstă între 18 și 80 de ani."); return; }
        if (step == 1 && values[1].trim().isEmpty()) { status.setText("Alege o opțiune pentru a continua."); return; }
        if (step == 2 && (!numberInRange(values[2], 130, 220) || !numberInRange(weightKg, 40, 250))) { status.setText("Verifică înălțimea (130–220 cm) și greutatea (40–250 kg)."); return; }
        if ((step == 3 || step == 4 || step == 6 || step == 7) && values[step].trim().isEmpty()) { status.setText("Alege o opțiune pentru a continua."); return; }
        status.setText("");
        if (step < STEP_TITLES.length - 1) { step++; renderStep(); } else saveAndGenerate(editProfileOnly);
    }

    private boolean numberInRange(String value, double min, double max) {
        try { double n = Double.parseDouble(value); return n >= min && n <= max; } catch (Exception e) { return false; }
    }

    private JSONObject profile() throws Exception {
        JSONObject p = new JSONObject();
        p.put("age", Integer.parseInt(values[0]));
        p.put("sex", values[1]);
        p.put("heightCm", Double.parseDouble(values[2]));
        p.put("weightKg", Double.parseDouble(weightKg));
        p.put("activity", values[3]);
        p.put("goal", values[4]);
        p.put("daysPerWeek", days);
        p.put("minutesPerSession", minutes);
        p.put("equipment", values[6]);
        p.put("diet", values[7]);
        p.put("limitations", values[8]);
        p.put("allergies", values[8]);
        if (!targetWeight.trim().isEmpty()) p.put("targetWeightKg", Double.parseDouble(targetWeight));
        if (!targetWeeks.trim().isEmpty()) p.put("targetWeeks", Integer.parseInt(targetWeeks));
        p.put("pregnancyOrNursing", "F".equals(values[1]) && pregnancyOrNursing);p.put("medicalCondition", medicalCondition);p.put("eatingDisorderHistory", eatingDisorderHistory);
        return p;
    }

    private void saveAndGenerate(boolean profileOnly) {
        if (loading) return;
        final JSONObject p;
        try { p = profile(); }
        catch (Exception e) { status.setText("Completează toate datele înainte de a continua."); return; }
        loading = true;
        nextButton.setEnabled(false);
        backButton.setEnabled(false);
        generationPanel.show();
        generationPanel.update(0, "Profilul", "Salvăm profilul tău.");
        io.execute(() -> {
            try {
                ApiClient.request(this, "/api/profile", "PUT", p, true);
                if (profileOnly) runOnUiThread(() -> {
                    android.widget.Toast.makeText(this, "Profil salvat.", android.widget.Toast.LENGTH_SHORT).show();
                    finish();
                });
                else runOnUiThread(() -> openPreferencesBeforePlan(p));
            } catch (Exception e) {
                runOnUiThread(() -> finishGenerationWithError(e.getMessage() == null ? "Nu am putut salva profilul." : e.getMessage()));
            }
        });
    }

    private void openPreferencesBeforePlan(JSONObject profile) {
        loading = false;
        generationPanel.hide();
        nextButton.setEnabled(true);
        backButton.setEnabled(true);
        pendingProfile = profile;
        status.setText(setupOnly
                ? "Alege preferințele alimentare; apoi generăm primul plan."
                : "Alege întâi alimentele preferate; apoi construim planul complet.");
        Intent intent = new Intent(this, FoodPreferenceActivity.class);
        intent.putExtra(FoodPreferenceActivity.EXTRA_AFTER_PROFILE, true);
        preferenceLauncher.launch(intent);
    }

    private void generateInitialPlan() {
        loading = true;
        nextButton.setEnabled(false);
        backButton.setEnabled(false);
        generationPanel.show();
        generationPanel.update(0, "Profilul", "Încărcăm profilul salvat pentru primul plan.");
        io.execute(() -> {
            try {
                JSONObject saved = ApiClient.request(this, "/api/profile", "GET", null, true);
                if (saved == null) throw new java.io.IOException("Profilul salvat nu este disponibil.");
                runOnUiThread(() -> {
                    if (!isFinishing() && !isDestroyed()) startPlanGeneration(saved);
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    if (!isFinishing() && !isDestroyed()) finishGenerationWithError(
                            e.getMessage() == null ? "Nu am putut încărca profilul." : e.getMessage());
                });
            }
        });
    }

    private void startPlanGeneration(JSONObject profile) {
        loading = true;
        nextButton.setEnabled(false);
        backButton.setEnabled(false);
        generationPanel.show();
        generationPanel.update(0, "Începem", "Pregătim cererea pentru planul tău.");
        generationCall = PlanGenerationClient.generate(this, profile, periodDays, new PlanGenerationClient.Listener() {
            @Override public void onProgress(int percent, String stage, String message) {
                generationPanel.update(percent, stage, message);
            }

            @Override public void onSuccess(JSONObject plan) {
                generationPanel.update(100, "Planul este gata", "Meniul și recomandările tale sunt pregătite.");
                loading = false;
                generationPanel.hide();
                nextButton.setEnabled(true);
                backButton.setEnabled(true);
                status.setTextColor(ActivityUi.ACCENT);
                status.setText("Planul este gata.");
                if (setupOnly) {
                    setResult(RESULT_OK);
                    finish();
                } else {
                    Intent i = new Intent(ProfileActivity.this, PlanActivity.class);
                    i.putExtra("plan", plan.toString());
                    startActivity(i);
                }
            }

            @Override public void onError(String message) {
                finishGenerationWithError(message == null || message.trim().isEmpty() ? "Nu am putut genera planul." : message);
            }
        });
    }

    private void finishGenerationWithError(String message) {
        loading = false;
        generationPanel.hide();
        if (generateOnly) {
            content.removeAllViews();
            MaterialCardView card = ActivityUi.card(this);
            LinearLayout panel = ActivityUi.column(this);
            int padding = ActivityUi.dp(this, 20);
            panel.setPadding(padding, padding, padding, padding);
            panel.addView(ActivityUi.text(this, "Primul plan nu a fost generat", 21, true));
            TextView detail = ActivityUi.text(this, message, 15, false);
            detail.setTextColor(ActivityUi.MUTED);
            detail.setPadding(0, ActivityUi.dp(this, 10), 0, ActivityUi.dp(this, 12));
            panel.addView(detail);
            ActivityUi.button(this, panel, "Reîncearcă").setOnClickListener(v -> generateInitialPlan());
            ActivityUi.secondaryButton(this, panel, "Revizuiește profilul").setOnClickListener(v -> {
                generateOnly = false;
                nextButton.setEnabled(true);
                backButton.setEnabled(true);
                step = 0;
                loadProfile();
                renderStep();
            });
            card.addView(panel);
            content.addView(card);
            status.setTextColor(Color.rgb(248, 113, 113));
            status.setText(message);
            return;
        }
        if (message.toLowerCase(java.util.Locale.ROOT).contains("siguran")
                || message.toLowerCase(java.util.Locale.ROOT).contains("tulbur")
                || message.toLowerCase(java.util.Locale.ROOT).contains("ritmul ales")) {
            content.removeAllViews();
            MaterialCardView block = ActivityUi.card(this);
            LinearLayout panel = ActivityUi.column(this);
            panel.setPadding(ActivityUi.dp(this,20),ActivityUi.dp(this,20),ActivityUi.dp(this,20),ActivityUi.dp(this,20));
            panel.addView(ActivityUi.text(this,"Planul alimentar este oprit pentru siguranța ta",21,true));
            TextView detail=ActivityUi.text(this,message+"\n\nNu este sfat medical. Cere ajutorul unui medic sau dietetician înainte de a urma ținte alimentare.",15,false);
            detail.setTextColor(ActivityUi.MUTED);detail.setPadding(0,ActivityUi.dp(this,10),0,ActivityUi.dp(this,12));panel.addView(detail);
            ActivityUi.button(this,panel,"Revizuiește profilul").setOnClickListener(v->{step=8;renderStep();status.setText("");});
            ActivityUi.secondaryButton(this,panel,"Înapoi la început").setOnClickListener(v->{step=0;renderStep();});
            block.addView(panel);content.addView(block);
        }
        status.setTextColor(Color.rgb(248, 113, 113));
        status.setText(message);
        nextButton.setEnabled(true);
        backButton.setEnabled(true);
    }

    private void loadProfile() {
        io.execute(() -> {
            try {
                JSONObject p = ApiClient.request(this, "/api/profile", "GET", null, true);
                runOnUiThread(() -> {
                    values[0] = p.optString("age", ""); values[1] = p.optString("sex", "");
                    values[2] = p.optString("heightCm", ""); weightKg = p.optString("weightKg", "");
                    values[3] = p.optString("activity", ""); values[4] = p.optString("goal", "");
                    days = p.optInt("daysPerWeek", 3); minutes = p.optInt("minutesPerSession", 45);
                    values[6] = p.optString("equipment", ""); values[7] = p.optString("diet", "NONE"); values[8] = p.optString("limitations", "");
                    targetWeight=p.isNull("targetWeightKg")?"":p.optString("targetWeightKg","");targetWeeks=p.isNull("targetWeeks")?"":p.optString("targetWeeks","");
                    pregnancyOrNursing="F".equals(values[1]) && p.optBoolean("pregnancyOrNursing",false);medicalCondition=p.optBoolean("medicalCondition",false);eatingDisorderHistory=p.optBoolean("eatingDisorderHistory",false);
                    renderStep();
                });
            } catch (Exception ignored) { }
        });
    }

    private String value(TextInputEditText v) { return v.getText() == null ? "" : v.getText().toString().trim(); }

    @Override protected void onDestroy() {
        super.onDestroy();
        io.shutdownNow();
        if (generationCall != null) generationCall.cancel();
        if (generationPanel != null) generationPanel.hide();
    }

    private static final class Option {
        final String icon, label, detail, value;
        Option(String icon, String label, String detail, String value) { this.icon = icon; this.label = label; this.detail = detail; this.value = value; }
    }
}

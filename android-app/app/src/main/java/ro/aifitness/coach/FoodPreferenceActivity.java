package ro.aifitness.coach;

import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.mikepenz.iconics.IconicsDrawable;

import org.json.JSONObject;

import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** 30-step food preference questionnaire, with options and saved selections supplied by FoodPreferenceClient. */
public class FoodPreferenceActivity extends AppCompatActivity {
    public static final String EXTRA_AFTER_PROFILE = "afterProfileCompletion";
    private static final Map<String, String> FOOD_NAME_RO = new HashMap<>();
    static {
        FOOD_NAME_RO.put("oat bran, cooked", "Tărâțe de ovăz, gătite");
        FOOD_NAME_RO.put("barley, pearled, cooked", "Orz decorticat, gătit");
        FOOD_NAME_RO.put("bulgur, cooked", "Bulgur, gătit");
        FOOD_NAME_RO.put("pasta, cooked, enriched, with added salt", "Paste îmbogățite, gătite, cu sare");
        FOOD_NAME_RO.put("quinoa, cooked", "Quinoa, gătită");
        FOOD_NAME_RO.put("rice, brown, long-grain, cooked (includes foods for usda's food distribution program)", "Orez brun cu bob lung, gătit");
        FOOD_NAME_RO.put("strawberries, raw", "Căpșuni, crude");
        FOOD_NAME_RO.put("apples, raw, fuji, with skin (includes foods for usda's food distribution program)", "Măr Fuji, crud, cu coajă");
        FOOD_NAME_RO.put("oranges, raw, california, valencias", "Portocală Valencia, crudă");
        FOOD_NAME_RO.put("blueberries, raw", "Afine, crude");
        FOOD_NAME_RO.put("bananas, raw", "Banană, crudă");
        FOOD_NAME_RO.put("yogurt, plain, low fat", "Iaurt simplu, cu puține grăsimi");
        FOOD_NAME_RO.put("yogurt, plain, whole milk", "Iaurt simplu, integral");
        FOOD_NAME_RO.put("milk, lowfat, fluid, 1% milkfat, protein fortified, with added vitamin a and vitamin d", "Lapte cu 1% grăsime, fortificat cu proteine și vitamine");
        FOOD_NAME_RO.put("yogurt, greek, plain, lowfat", "Iaurt grecesc simplu, cu puține grăsimi");
        FOOD_NAME_RO.put("cheese, mozzarella, low moisture, part-skim", "Mozzarella cu umiditate redusă, parțial degresată");
        FOOD_NAME_RO.put("egg, whole, cooked, hard-boiled", "Ou fiert tare");
        FOOD_NAME_RO.put("egg, whole, cooked, scrambled", "Ou jumări");
        FOOD_NAME_RO.put("nuts, almond butter, plain, with salt added", "Unt de migdale simplu, cu sare");
        FOOD_NAME_RO.put("nuts, almond butter, plain, without salt added", "Unt de migdale simplu, fără sare");
        FOOD_NAME_RO.put("nuts, walnuts, english", "Nuci");
        FOOD_NAME_RO.put("seeds, chia seeds, dried", "Semințe de chia, uscate");
        FOOD_NAME_RO.put("seeds, sunflower seed kernels from shell, dry roasted, with salt added", "Miez de semințe de floarea-soarelui, copt cu sare");
        FOOD_NAME_RO.put("chicken, broiler or fryers, breast, skinless, boneless, meat only, cooked, braised", "Piept de pui dezosat, fără piele, gătit înăbușit");
        FOOD_NAME_RO.put("fish, salmon, atlantic, farmed, cooked, dry heat", "Somon atlantic de acvacultură, gătit");
        FOOD_NAME_RO.put("fish, lingcod, cooked, dry heat", "Pește lingcod, gătit");
        FOOD_NAME_RO.put("crustaceans, shrimp, cooked", "Creveți, gătiți");
        FOOD_NAME_RO.put("fish, tuna, light, canned in oil, drained solids", "Ton ușor conservat în ulei, scurs");
        FOOD_NAME_RO.put("beef composite, separable lean only, trimmed to 1/8\" fat, choice, cooked", "Carne de vită slabă, gătită");
        FOOD_NAME_RO.put("lentils, mature seeds, cooked, boiled, without salt", "Linte fiartă, fără sare");
        FOOD_NAME_RO.put("beans, black turtle, mature seeds, cooked, boiled, with salt", "Fasole neagră, fiartă cu sare");
        FOOD_NAME_RO.put("chickpeas (garbanzo beans, bengal gram), mature seeds, cooked, boiled, with salt", "Năut fiert cu sare");
        FOOD_NAME_RO.put("tofu, firm, prepared with calcium sulfate and magnesium chloride (nigari)", "Tofu ferm, cu săruri minerale");
        FOOD_NAME_RO.put("broccoli, cooked, boiled, drained, with salt", "Broccoli fiert și scurs, cu sare");
        FOOD_NAME_RO.put("carrots, cooked, boiled, drained, with salt", "Morcovi fierți și scurși, cu sare");
        FOOD_NAME_RO.put("sweet potato, cooked, baked in skin, flesh, with salt", "Cartof dulce copt, cu sare");
        FOOD_NAME_RO.put("malabar spinach, cooked", "Spanac Malabar, gătit");
        FOOD_NAME_RO.put("peppers, sweet, red, raw", "Ardei roșu dulce, crud");
        FOOD_NAME_RO.put("cabbage, cooked, boiled, drained, without salt", "Varză fiartă și scursă, fără sare");
        FOOD_NAME_RO.put("edamame, frozen, prepared", "Edamame, preparat");
    }
    private final ExecutorService imageIo = Executors.newFixedThreadPool(2);
    private final Map<String, Long> selections = new HashMap<>();
    private final List<MaterialCardView> optionCards = new ArrayList<>();

    private FrameLayout pageRoot;
    private LinearLayout shell, content;
    private LinearProgressIndicator progress;
    private TextView counter, section, questionText, status;
    private MaterialButton backButton, nextButton;
    private FoodPreferenceClient.Call questionsCall, answersCall, saveCall;
    private FoodPreferenceClient.Questionnaire questionnaire;
    private JSONObject classification;
    private int currentQuestion = 0;
    private boolean loading = true;
    private boolean savedSetReceived = false;
    private boolean afterProfileCompletion = false;
    private Bundle draftAnswers;
    private int draftQuestion;
    private int displayedQuestion = -1;
    private ScrollView scroll;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        afterProfileCompletion = getIntent().getBooleanExtra(EXTRA_AFTER_PROFILE, false);
        if (state != null) {
            draftAnswers = state.getBundle("draftAnswers");
            draftQuestion = state.getInt("draftQuestion");
        }
        buildShell();
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override public void handleOnBackPressed() {
                if (loading) return;
                if (currentQuestion > 0) { currentQuestion--; renderQuestion(); }
                else finish();
            }
        });
        showLoading();
        loadData();
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        if (displayedQuestion >= 0) {
            Bundle answers = new Bundle();
            for (Map.Entry<String, Long> entry : selections.entrySet()) {
                answers.putLong(entry.getKey(), entry.getValue());
            }
            state.putBundle("draftAnswers", answers);
            state.putInt("draftQuestion", currentQuestion);
        } else if (draftAnswers != null) {
            state.putBundle("draftAnswers", draftAnswers);
            state.putInt("draftQuestion", draftQuestion);
        }
    }

    private void buildShell() {
        pageRoot = new FrameLayout(this);
        pageRoot.setBackgroundColor(ActivityUi.BG);
        shell = ActivityUi.column(this);
        shell.setPadding(ActivityUi.dp(this, 20), ActivityUi.dp(this, 14), ActivityUi.dp(this, 20), ActivityUi.dp(this, 10));
        scroll = ActivityUi.pageScroll(this);
        scroll.addView(shell);
        pageRoot.addView(scroll, new FrameLayout.LayoutParams(-1, -1));
        ActivityUi.installPage(this, pageRoot);

        LinearLayout top = ActivityUi.row(this);
        TextView back = ActivityUi.text(this, "‹", 34, false);
        back.setGravity(Gravity.CENTER);
        back.setMinimumHeight(ActivityUi.dp(this, 48));
        back.setContentDescription("Înapoi");
        top.addView(back, new LinearLayout.LayoutParams(ActivityUi.dp(this, 48), -2));
        back.setOnClickListener(v -> navigateBack());
        TextView brand = ActivityUi.text(this, "PREFERINȚE ALIMENTARE", 11, true);
        brand.setTextColor(ActivityUi.MUTED);
        brand.setLetterSpacing(.1f);
        LinearLayout.LayoutParams brandParams = new LinearLayout.LayoutParams(0, -2, 1);
        brandParams.leftMargin = ActivityUi.dp(this, 10);
        top.addView(brand, brandParams);
        shell.addView(top);

        progress = new LinearProgressIndicator(this);
        progress.setTrackColor(ActivityUi.SURFACE_RAISED);
        progress.setIndicatorColor(ActivityUi.ACCENT);
        progress.setTrackThickness(ActivityUi.dp(this, 5));
        LinearLayout.LayoutParams pp = new LinearLayout.LayoutParams(-1, ActivityUi.dp(this, 5));
        pp.topMargin = ActivityUi.dp(this, 10);
        pp.bottomMargin = ActivityUi.dp(this, 16);
        shell.addView(progress, pp);

        counter = ActivityUi.text(this, "", 12, true);
        counter.setTextColor(ActivityUi.ACCENT);
        shell.addView(counter);
        section = ActivityUi.text(this, "", 12, true);
        section.setTextColor(ActivityUi.MUTED);
        section.setLetterSpacing(.08f);
        LinearLayout.LayoutParams sectionParams = new LinearLayout.LayoutParams(-1, -2);
        sectionParams.topMargin = ActivityUi.dp(this, 8);
        shell.addView(section, sectionParams);
        questionText = ActivityUi.text(this, "", 25, true);
        LinearLayout.LayoutParams titleParams = new LinearLayout.LayoutParams(-1, -2);
        titleParams.topMargin = ActivityUi.dp(this, 5);
        titleParams.bottomMargin = ActivityUi.dp(this, 8);
        shell.addView(questionText, titleParams);

        content = ActivityUi.column(this);
        shell.addView(content);

        status = ActivityUi.text(this, "", 13, false);
        status.setTextColor(ActivityUi.MUTED);
        shell.addView(status);
        LinearLayout footer = ActivityUi.row(this);
        backButton = ActivityUi.secondaryButton(this, footer, "Înapoi");
        nextButton = ActivityUi.button(this, footer, "Continuă");
        ActivityUi.arrangeActions(this, footer, backButton, nextButton);
        shell.addView(footer);
        backButton.setOnClickListener(v -> navigateBack());
        nextButton.setOnClickListener(v -> advance());
    }

    private void showLoading() {
        loading = true;
        counter.setText("PREGĂTIM CHESTIONARUL");
        section.setText("");
        questionText.setText("Alegem împreună ce ți se potrivește.");
        content.removeAllViews();
        MaterialCardView card = ActivityUi.card(this);
        LinearLayout body = ActivityUi.column(this);
        body.setGravity(Gravity.CENTER_HORIZONTAL);
        body.setPadding(ActivityUi.dp(this, 20), ActivityUi.dp(this, 28), ActivityUi.dp(this, 20), ActivityUi.dp(this, 28));
        ImageView icon = iconView("faw-carrot", 44);
        body.addView(icon, new LinearLayout.LayoutParams(ActivityUi.dp(this, 72), ActivityUi.dp(this, 72)));
        TextView message = ActivityUi.text(this, "Se încarcă 30 de alegeri alimentare…", 15, false);
        message.setTextColor(ActivityUi.MUTED);
        message.setGravity(Gravity.CENTER);
        message.setPadding(0, ActivityUi.dp(this, 16), 0, 0);
        body.addView(message);
        card.addView(body);
        content.addView(card);
        backButton.setEnabled(false);
        nextButton.setEnabled(false);
    }

    private void loadData() {
        if (questionsCall != null) questionsCall.cancel();
        if (answersCall != null) answersCall.cancel();
        questionnaire = null;
        savedSetReceived = false;
        questionsCall = FoodPreferenceClient.loadQuestionnaire(this, new FoodPreferenceClient.Callback<FoodPreferenceClient.Questionnaire>() {
            @Override public void onSuccess(FoodPreferenceClient.Questionnaire value) {
                questionnaire = value;
                maybeStartQuestionnaire();
            }
            @Override public void onError(String message) { showLoadError(message); }
        });
        answersCall = FoodPreferenceClient.loadSavedAnswers(this, new FoodPreferenceClient.Callback<FoodPreferenceClient.SavedAnswers>() {
            @Override public void onSuccess(FoodPreferenceClient.SavedAnswers saved) {
                selections.clear();
                if (saved.answers != null) selections.putAll(saved.answers);
                classification = saved.classification;
                savedSetReceived = true;
                maybeStartQuestionnaire();
            }
            @Override public void onError(String message) { showLoadError(message); }
        });
    }

    private void maybeStartQuestionnaire() {
        if (questionnaire == null || !savedSetReceived) return;
        if (questionnaire.questions == null || questionnaire.questions.size() != 30) {
            showLoadError("Chestionarul nu conține cele 30 de alegeri așteptate.");
            return;
        }
        loading = false;
        backButton.setEnabled(true);
        nextButton.setEnabled(true);
        nextButton.setOnClickListener(v -> advance());
        Map<String, Long> compatible = new HashMap<>();
        if (draftAnswers != null) {
            for (String id : draftAnswers.keySet()) selections.put(id, draftAnswers.getLong(id));
        }
        for (FoodPreferenceClient.Question question : questionnaire.questions) {
            Long savedId = selections.get(question.id);
            for (FoodPreferenceClient.FoodOption option : question.options) {
                if (savedId != null && savedId.longValue() == option.foodId) {
                    compatible.put(question.id, savedId);
                    break;
                }
            }
        }
        selections.clear();
        selections.putAll(compatible);
        if (draftAnswers != null) {
            draftAnswers = null;
            currentQuestion = Math.min(draftQuestion, questionnaire.questions.size() - 1);
            renderQuestion();
        } else if (selections.size() == questionnaire.questions.size()) {
            if (afterProfileCompletion) {
                completeForProfile();
                return;
            }
            renderResults();
        } else {
            currentQuestion = firstUnansweredQuestion();
            renderQuestion();
        }
    }

    private int firstUnansweredQuestion() {
        for (int i = 0; i < questionnaire.questions.size(); i++) {
            if (!selections.containsKey(questionnaire.questions.get(i).id)) return i;
        }
        return 0;
    }

    private void renderQuestion() {
        if (displayedQuestion != currentQuestion) scroll.scrollTo(0, 0);
        displayedQuestion = currentQuestion;
        FoodPreferenceClient.Question q = questionnaire.questions.get(currentQuestion);
        nextButton.setOnClickListener(v -> advance());
        String meal = mealLabel(q.mealSlot);
        int mealQuestion = questionNumberInMeal(q);
        counter.setText(String.format(Locale.getDefault(), "%02d / 30", currentQuestion + 1));
        section.setText(meal.toUpperCase(Locale.ROOT) + "  ·  " + mealQuestion + " / 10");
        questionText.setText(q.prompt == null || q.prompt.trim().isEmpty() ? "Ce ai prefera să mănânci?" : q.prompt);
        progress.setProgressCompat((currentQuestion + 1) * 100 / 30, true);
        backButton.setVisibility(View.VISIBLE);
        backButton.setEnabled(currentQuestion > 0);
        nextButton.setEnabled(selections.containsKey(q.id));
        nextButton.setText(currentQuestion == 29 ? "Salvează alegerile" : "Continuă");
        status.setText("Alege o singură opțiune. Valorile afișate sunt per 100 g.");
        content.removeAllViews();
        optionCards.clear();
        if (q.options == null || q.options.size() != 2) {
            status.setText("Pentru această întrebare nu au fost încărcate două opțiuni.");
            nextButton.setEnabled(false);
            return;
        }
        for (FoodPreferenceClient.FoodOption option : q.options) {
            boolean selected = selections.containsKey(q.id) && selections.get(q.id) == option.foodId;
            MaterialCardView card = foodOptionCard(q, option, selected);
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
            p.bottomMargin = ActivityUi.dp(this, 12);
            content.addView(card, p);
            optionCards.add(card);
            card.setOnClickListener(v -> select(q, option));
        }
        if (currentQuestion == 0) backButton.setVisibility(View.INVISIBLE);
    }

    private MaterialCardView foodOptionCard(FoodPreferenceClient.Question q, FoodPreferenceClient.FoodOption option, boolean selected) {
        MaterialCardView card = ActivityUi.card(this);
        card.setCardBackgroundColor(selected ? ActivityUi.SURFACE_RAISED : ActivityUi.SURFACE);
        card.setStrokeColor(selected ? ActivityUi.ACCENT : ActivityUi.BORDER);
        card.setStrokeWidth(ActivityUi.dp(this, selected ? 2 : 1));
        card.setMinimumHeight(ActivityUi.dp(this, 188));
        card.setClickable(true);
        card.setFocusable(true);
        String displayName = localizedFoodName(option.name);
        card.setContentDescription(displayName + (selected ? ", selectat" : ", atinge pentru a selecta"));

        boolean stacked = ActivityUi.stackControls(this);
        LinearLayout body = stacked ? ActivityUi.column(this) : ActivityUi.row(this);
        body.setMinimumHeight(ActivityUi.dp(this, 188));
        body.setPadding(ActivityUi.dp(this, 16), ActivityUi.dp(this, 16), ActivityUi.dp(this, 16), ActivityUi.dp(this, 16));
        MaterialCardView imageBox = ActivityUi.card(this);
        imageBox.setRadius(ActivityUi.dp(this, 16));
        imageBox.setCardBackgroundColor(ActivityUi.SURFACE_RAISED);
        ImageView foodImage = iconView(iconFor(option.name, option.category), 36);
        foodImage.setTag(option.foodId);
        foodImage.setContentDescription("Ilustrație pentru " + displayName);
        int localImageId = getResources().getIdentifier("food_" + option.foodId, "drawable", getPackageName());
        if (localImageId != 0) {
            foodImage.setScaleType(ImageView.ScaleType.CENTER_CROP);
            foodImage.setImageResource(localImageId);
        } else {
            String imageUrl = option.imageUrl == null ? "" : option.imageUrl.trim();
            if (!imageUrl.trim().isEmpty()) {
                foodImage.setScaleType(ImageView.ScaleType.CENTER_CROP);
                loadImage(imageUrl, foodImage);
            }
        }
        imageBox.addView(foodImage, new MaterialCardView.LayoutParams(ActivityUi.dp(this, 76), ActivityUi.dp(this, 76)));
        LinearLayout.LayoutParams imageParams = new LinearLayout.LayoutParams(ActivityUi.dp(this, 76), ActivityUi.dp(this, 76));
        if (stacked) imageParams.bottomMargin = ActivityUi.dp(this, 10);
        else imageParams.setMarginEnd(ActivityUi.dp(this, 14));
        body.addView(imageBox, imageParams);

        LinearLayout details = ActivityUi.column(this);
        TextView name = ActivityUi.text(this, displayName, 17, true);
        details.addView(name);
        if (!TextUtils.isEmpty(option.category)) {
            TextView category = ActivityUi.text(this, localizedCategory(option.category), 12, false);
            category.setTextColor(ActivityUi.MUTED);
            category.setPadding(0, ActivityUi.dp(this, 3), 0, ActivityUi.dp(this, 8));
            details.addView(category);
        }
        if (option.nutrientsPer100g != null) {
            TextView kcal = ActivityUi.text(this, format(option.nutrientsPer100g.kcal) + " kcal / 100 g", 14, true);
            kcal.setTextColor(ActivityUi.ACCENT);
            details.addView(kcal);
            TextView macros = ActivityUi.text(this, "Proteine " + format(option.nutrientsPer100g.proteinG) + " g\nCarbohidrați "
                    + format(option.nutrientsPer100g.carbsG) + " g · Grăsimi " + format(option.nutrientsPer100g.fatG) + " g", 12, false);
            macros.setTextColor(ActivityUi.MUTED);
            macros.setPadding(0, ActivityUi.dp(this, 4), 0, 0);
            details.addView(macros);
        }
        body.addView(details, stacked ? new LinearLayout.LayoutParams(-1, -2)
                : new LinearLayout.LayoutParams(0, -2, 1));
        TextView check = ActivityUi.text(this, selected ? "●" : "○", 20, true);
        check.setTextColor(selected ? ActivityUi.ACCENT : ActivityUi.MUTED);
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(-2, -2);
        cp.leftMargin = ActivityUi.dp(this, 7);
        body.addView(check, cp);
        card.addView(body);
        return card;
    }

    private void select(FoodPreferenceClient.Question q, FoodPreferenceClient.FoodOption option) {
        if (loading) return;
        selections.put(q.id, option.foodId);
        status.setText("Selectat: " + option.name);
        nextButton.setEnabled(true);
        renderQuestion();
    }

    private void advance() {
        FoodPreferenceClient.Question q = questionnaire.questions.get(currentQuestion);
        if (!selections.containsKey(q.id)) {
            status.setText("Alege una dintre cele două variante pentru a continua.");
            return;
        }
        if (currentQuestion < 29) {
            currentQuestion++;
            renderQuestion();
        } else submitAnswers();
    }

    private void navigateBack() {
        if (loading) return;
        if (currentQuestion > 0) { currentQuestion--; renderQuestion(); }
        else finish();
    }

    private void submitAnswers() {
        loading = true;
        backButton.setEnabled(false);
        nextButton.setEnabled(false);
        status.setText("Salvăm cele 30 de alegeri…");
        FoodPreferenceClient.Questionnaire current = questionnaire;
        saveCall = FoodPreferenceClient.saveAnswers(this, current, new HashMap<>(selections), new FoodPreferenceClient.Callback<FoodPreferenceClient.SaveResult>() {
            @Override public void onSuccess(FoodPreferenceClient.SaveResult result) {
                loading = false;
                classification = result.classification;
                renderResults();
            }
            @Override public void onError(String message) {
                loading = false;
                backButton.setEnabled(currentQuestion > 0);
                nextButton.setEnabled(selections.containsKey(questionnaire.questions.get(currentQuestion).id));
                status.setText(message == null ? "Nu am putut salva răspunsurile." : message);
            }
        });
    }

    private void renderResults() {
        displayedQuestion = -1;
        scroll.scrollTo(0, 0);
        loading = false;
        counter.setText("RĂSPUNSURILE TALE");
        section.setText("PREFERINȚE SALVATE");
        questionText.setText("Așa arată alegerile tale alimentare.");
        progress.setProgressCompat(100, true);
        content.removeAllViews();
        backButton.setVisibility(View.VISIBLE);
        backButton.setEnabled(true);
        nextButton.setEnabled(true);
        nextButton.setText(afterProfileCompletion ? "Mergi la Acasă" : "Înapoi la profil");
        nextButton.setOnClickListener(v -> {
            if (afterProfileCompletion) completeForProfile();
            else finish();
        });
        status.setText("Poți reveni oricând ca să modifici răspunsurile.");

        MaterialCardView classificationCard = ActivityUi.card(this);
        classificationCard.setCardBackgroundColor(ActivityUi.SURFACE_RAISED);
        LinearLayout classificationBody = ActivityUi.column(this);
        classificationBody.setPadding(ActivityUi.dp(this, 18), ActivityUi.dp(this, 18), ActivityUi.dp(this, 18), ActivityUi.dp(this, 18));
        TextView title = ActivityUi.text(this, classificationLabel(classification), 20, true);
        title.setTextColor(ActivityUi.ACCENT);
        classificationBody.addView(title);
        TextView desc = ActivityUi.text(this, "Am salvat opțiunile tale pentru micul dejun, prânz și cină.", 14, false);
        String detail = classificationDescription(classification);
        if (!detail.trim().isEmpty()) desc.setText(detail);
        desc.setTextColor(ActivityUi.MUTED);
        desc.setPadding(0, ActivityUi.dp(this, 7), 0, 0);
        classificationBody.addView(desc);
        classificationCard.addView(classificationBody);
        content.addView(classificationCard);

        ActivityUi.section(this, content, "ALEGERI COMPLETATE");
        addMealResult("BREAKFAST", "Mic dejun", "faw-mug-hot");
        addMealResult("LUNCH", "Prânz", "faw-utensils");
        addMealResult("DINNER", "Cină", "faw-moon");

        MaterialButton edit = ActivityUi.secondaryButton(this, content, "Editează răspunsurile");
        edit.setOnClickListener(v -> { currentQuestion = 0; renderQuestion(); });
    }

    private void completeForProfile() {
        setResult(RESULT_OK);
        finish();
    }

    private void addMealResult(String mealSlot, String title, String icon) {
        MaterialCardView card = ActivityUi.card(this);
        LinearLayout body = ActivityUi.column(this);
        body.setPadding(ActivityUi.dp(this, 16), ActivityUi.dp(this, 15), ActivityUi.dp(this, 16), ActivityUi.dp(this, 15));
        LinearLayout heading = ActivityUi.row(this);
        ImageView glyph = iconView(icon, 22);
        heading.addView(glyph, new LinearLayout.LayoutParams(ActivityUi.dp(this, 34), ActivityUi.dp(this, 34)));
        TextView titleView = ActivityUi.text(this, title + " · 10 alegeri", 16, true);
        LinearLayout.LayoutParams titleParams = new LinearLayout.LayoutParams(0, -2, 1);
        titleParams.leftMargin = ActivityUi.dp(this, 10);
        heading.addView(titleView, titleParams);
        body.addView(heading);
        for (FoodPreferenceClient.Question question : questionnaire.questions) {
            if (!mealSlot.equalsIgnoreCase(question.mealSlot)) continue;
            Long foodId = selections.get(question.id);
            if (foodId == null) continue;
            for (FoodPreferenceClient.FoodOption option : question.options) {
                if (option.foodId == foodId) {
                    TextView chosen = ActivityUi.text(this, "• " + localizedFoodName(option.name), 13, false);
                    chosen.setTextColor(ActivityUi.MUTED);
                    chosen.setPadding(0, ActivityUi.dp(this, 6), 0, 0);
                    body.addView(chosen);
                    break;
                }
            }
        }
        card.addView(body);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.bottomMargin = ActivityUi.dp(this, 9);
        content.addView(card, p);
    }

    private String classificationLabel(JSONObject value) {
        if (value == null) return "Preferințele tale sunt salvate";
        if (value.optJSONObject("preferredCategories") != null) return "Profilul tău alimentar";
        for (String key : new String[]{"label", "name", "type", "classification", "summary", "pattern", "profile"}) {
            String text = value.optString(key, "");
            if (!text.trim().isEmpty() && !"null".equalsIgnoreCase(text)) return text;
        }
        return "Profil alimentar salvat";
    }

    private String classificationDescription(JSONObject value) {
        if (value == null) return "Am salvat opțiunile tale pentru micul dejun, prânz și cină.";
        JSONObject categories = value.optJSONObject("preferredCategories");
        if (categories != null) {
            StringBuilder description = new StringBuilder();
            appendPreferredCategory(description, categories, "BREAKFAST", "Mic dejun");
            appendPreferredCategory(description, categories, "LUNCH", "Prânz");
            appendPreferredCategory(description, categories, "DINNER", "Cină");
            String source = value.optString("source", "").toUpperCase(Locale.ROOT);
            if (description.length() > 0) description.append('\n');
            description.append(source.contains("OLLAMA") || source.contains("AI")
                    ? "Clasificare realizată de agentul AI local."
                    : "Clasificare realizată cu reguli locale de rezervă.");
            return description.toString();
        }
        for (String key : new String[]{"description", "advice", "recommendation", "details"}) {
            String text = value.optString(key, "");
            if (!text.trim().isEmpty() && !"null".equalsIgnoreCase(text)) return text;
        }
        return "Am salvat opțiunile tale pentru micul dejun, prânz și cină.";
    }

    private void appendPreferredCategory(StringBuilder out, JSONObject categories, String key, String mealLabel) {
        String category = categories.optString(key, "");
        if (category.trim().isEmpty() || "null".equalsIgnoreCase(category)) return;
        if (out.length() > 0) out.append('\n');
        out.append(mealLabel).append(": mai multe alegeri din grupa ").append(categoryLabel(category)).append('.');
    }

    private String categoryLabel(String raw) {
        switch (raw.trim().toUpperCase(Locale.ROOT)) {
            case "CARNE_PESTE": return "carne/pește";
            case "CARNE": return "carne";
            case "PESTE": return "pește";
            case "LEGUME": return "legume";
            case "FRUCTE": return "fructe";
            case "LACTATE": return "lactate";
            case "CEREALE": return "cereale";
            case "LEGUMINOASE": return "leguminoase";
            case "NUCI_SEMINTE": return "nuci și semințe";
            case "OUA": return "ouă";
            case "GRASIMI": return "grăsimi și uleiuri";
            case "CONDIMENTE": return "condimente";
            case "ALTELE": return "alte alimente";
            default: return raw.replace('_', ' ').toLowerCase(Locale.forLanguageTag("ro-RO"));
        }
    }

    private void showLoadError(String message) {
        loading = false;
        counter.setText("NU AM PUTUT ÎNCĂRCA");
        section.setText("");
        questionText.setText("Chestionarul nu este disponibil chiar acum.");
        status.setText(message == null ? "Verifică conexiunea și încearcă din nou." : message);
        content.removeAllViews();
        backButton.setEnabled(true);
        nextButton.setEnabled(true);
        nextButton.setText("Reîncearcă");
        nextButton.setOnClickListener(v -> {
            nextButton.setOnClickListener(w -> advance());
            showLoading();
            loadData();
        });
        ActivityUi.secondaryButton(this, content, "Deschide profilul").setOnClickListener(v -> startActivity(new Intent(this, ProfileActivity.class)));
    }

    private ImageView iconView(String icon, int sizeDp) {
        ImageView view = new ImageView(this);
        view.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        IconicsDrawable drawable = new IconicsDrawable(this, icon);
        drawable.setSizeXPx(ActivityUi.dp(this, sizeDp));
        drawable.setSizeYPx(ActivityUi.dp(this, sizeDp));
        drawable.setColorList(android.content.res.ColorStateList.valueOf(ActivityUi.ACCENT));
        view.setImageDrawable(drawable);
        return view;
    }

    private String mealLabel(String mealType) {
        if (mealType == null) return "Masă";
        switch (mealType.toUpperCase(Locale.ROOT)) {
            case "BREAKFAST": return "Mic dejun";
            case "LUNCH": return "Prânz";
            case "DINNER": return "Cină";
            default: return mealType;
        }
    }

    private int questionNumberInMeal(FoodPreferenceClient.Question q) {
        if (q.slotQuestionNumber >= 1 && q.slotQuestionNumber <= 10) return q.slotQuestionNumber;
        int mealStart = "BREAKFAST".equalsIgnoreCase(q.mealSlot) ? 0 : "LUNCH".equalsIgnoreCase(q.mealSlot) ? 10 : 20;
        return currentQuestion - mealStart + 1;
    }

    private String iconFor(String rawName, String rawCategory) {
        String item = rawName == null ? "" : rawName.toLowerCase(Locale.ROOT);
        String category = rawCategory == null ? "" : rawCategory.toLowerCase(Locale.ROOT);
        String name = item + " " + category;
        if (name.contains("fish") || name.contains("seafood") || name.contains("salmon") || name.contains("pește")) return "faw-fish";
        if (name.contains("chicken") || name.contains("poultry") || name.contains("turkey") || name.contains("pui")) return "faw-drumstick-bite";
        if (item.contains("egg")) return "faw-egg";
        if (item.contains("dairy") || item.contains("milk") || item.contains("cheese") || item.contains("yogurt")) return "faw-cheese";
        if (name.contains("grain") || name.contains("bread") || name.contains("oat") || name.contains("rice") || name.contains("cereal")) return "faw-bread-slice";
        if (name.contains("fruit") || item.contains("apple") || item.contains("banana")) return "faw-apple-alt";
        if (category.contains("nut and seed") || item.contains("nuts") || item.contains("seeds")) return "faw-seedling";
        if (name.contains("vegetable") || name.contains("vegetarian") || name.contains("salad") || name.contains("legume")) return "faw-carrot";
        if (name.contains("meat") || name.contains("beef") || name.contains("pork")) return "faw-hamburger";
        return "faw-utensils";
    }

    private String localizedFoodName(String sourceName) {
        if (sourceName == null) return "Aliment";
        String translated = FOOD_NAME_RO.get(sourceName.trim().toLowerCase(Locale.ROOT));
        return translated == null ? sourceName : translated;
    }

    private String localizedCategory(String sourceCategory) {
        if (sourceCategory == null) return "";
        switch (sourceCategory.trim().toLowerCase(Locale.ROOT)) {
            case "cereal grains and pasta": return "Cereale și paste";
            case "fruits and fruit juices": return "Fructe";
            case "dairy and egg products": return "Lactate și ouă";
            case "nut and seed products": return "Nuci și semințe";
            case "poultry products": return "Carne de pasăre";
            case "finfish and shellfish products": return "Pește și fructe de mare";
            case "beef products": return "Carne de vită";
            case "legumes and legume products": return "Leguminoase";
            case "vegetables and vegetable products": return "Legume";
            default: return sourceCategory;
        }
    }

    private void loadImage(String url, ImageView target) {
        imageIo.execute(() -> {
            HttpURLConnection connection = null;
            try {
                connection = (HttpURLConnection) new URL(url).openConnection();
                connection.setConnectTimeout(3500);
                connection.setReadTimeout(3500);
                connection.connect();
                if (connection.getResponseCode() < 200 || connection.getResponseCode() >= 300) return;
                try (InputStream input = connection.getInputStream()) {
                    Bitmap bitmap = BitmapFactory.decodeStream(input);
                    if (bitmap != null) runOnUiThread(() -> target.setImageBitmap(bitmap));
                }
            } catch (Exception ignored) {
                // Keep the local category icon if an optional photo can't be loaded.
            } finally { if (connection != null) connection.disconnect(); }
        });
    }

    private String format(double value) { return String.format(Locale.getDefault(), "%.1f", value); }

    @Override public void onDestroy() {
        super.onDestroy();
        imageIo.shutdownNow();
        if (questionsCall != null) questionsCall.cancel();
        if (answersCall != null) answersCall.cancel();
        if (saveCall != null) saveCall.cancel();
    }
}

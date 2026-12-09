package ro.aifitness.coach;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicBoolean;

/** Authenticated Android client for the food-preference questionnaire and saved answers. */
public final class FoodPreferenceClient {
    private static final String QUESTIONNAIRE_PATH = "/api/food-preferences/questionnaire";
    private static final String ANSWERS_PATH = "/api/food-preferences/answers";
    private static final ExecutorService IO = Executors.newFixedThreadPool(2);
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private FoodPreferenceClient() {}

    public interface Callback<T> {
        /** Runs on the main thread. */
        void onSuccess(T result);

        /** Runs on the main thread with a user-displayable message. */
        void onError(String message);
    }

    /** Fetches the stable 30-question questionnaire and its two options per question. */
    public static Call loadQuestionnaire(Context context, Callback<Questionnaire> callback) {
        requireInputs(context, callback);
        Context appContext = context.getApplicationContext();
        return submit(appContext, callback, () -> parseQuestionnaire(
                ApiClient.request(appContext, QUESTIONNAIRE_PATH, "GET", null, true)));
    }

    /** Fetches the current user's saved choices; an empty answers map means not completed. */
    public static Call loadSavedAnswers(Context context, Callback<SavedAnswers> callback) {
        requireInputs(context, callback);
        Context appContext = context.getApplicationContext();
        return submit(appContext, callback, () -> parseSavedAnswers(
                ApiClient.request(appContext, ANSWERS_PATH, "GET", null, true)));
    }

    /**
     * Saves all 30 selections. Every selected food ID must be one of that question's
     * two options. The backend replaces the user's prior set atomically/idempotently.
     */
    public static Call saveAnswers(
            Context context,
            Questionnaire questionnaire,
            Map<String, Long> selections,
            Callback<SaveResult> callback
    ) {
        requireInputs(context, callback);
        if (questionnaire == null || selections == null) {
            throw new IllegalArgumentException("Chestionarul si selectiile sunt obligatorii.");
        }
        JSONObject requestBody = buildAnswersBody(questionnaire, selections);
        Context appContext = context.getApplicationContext();
        return submit(appContext, callback, () -> parseSaveResult(
                ApiClient.request(appContext, ANSWERS_PATH, "PUT", requestBody, true)));
    }

    private static void requireInputs(Context context, Callback<?> callback) {
        if (context == null || callback == null) {
            throw new IllegalArgumentException("Contextul si callback-ul sunt obligatorii.");
        }
    }

    private static <T> Call submit(Context context, Callback<T> callback, Request<T> request) {
        Call call = new Call();
        call.future = IO.submit(() -> {
            try {
                T result = request.run();
                if (!call.isCancelled()) {
                    MAIN.post(() -> {
                        if (!call.isCancelled()) callback.onSuccess(result);
                    });
                }
            } catch (Exception e) {
                if (!call.isCancelled()) {
                    String message = e.getMessage();
                    if (message == null || message.trim().isEmpty()) {
                        message = "Nu am putut comunica cu serverul. Incearca din nou.";
                    }
                    final String error = message;
                    MAIN.post(() -> {
                        if (!call.isCancelled()) callback.onError(error);
                    });
                }
            }
        });
        return call;
    }

    private static Questionnaire parseQuestionnaire(JSONObject response) throws IOException {
        JSONArray questionsJson = response.optJSONArray("questions");
        if (questionsJson == null || questionsJson.length() != 30) {
            throw new IOException("Serverul nu a returnat cele 30 de intrebari asteptate.");
        }

        List<Question> questions = new ArrayList<>(questionsJson.length());
        Set<String> questionIds = new HashSet<>();
        Map<String, Integer> slotCounts = new HashMap<>();
        for (int i = 0; i < questionsJson.length(); i++) {
            JSONObject questionJson = questionsJson.optJSONObject(i);
            if (questionJson == null) {
                throw new IOException("Format invalid pentru intrebarea " + (i + 1) + ".");
            }
            String id = questionJson.optString("id", "");
            String mealSlot = questionJson.optString("mealSlot", "");
            String prompt = questionJson.optString("question", "");
            JSONArray optionsJson = questionJson.optJSONArray("options");
            if (id.trim().isEmpty() || prompt.trim().isEmpty() || !isMealSlot(mealSlot)
                    || optionsJson == null || optionsJson.length() != 2 || !questionIds.add(id)) {
                throw new IOException("Date incomplete sau invalide pentru intrebarea " + (i + 1) + ".");
            }

            List<FoodOption> options = new ArrayList<>(2);
            Set<Long> foodIds = new HashSet<>();
            for (int optionIndex = 0; optionIndex < optionsJson.length(); optionIndex++) {
                JSONObject optionJson = optionsJson.optJSONObject(optionIndex);
                if (optionJson == null) {
                    throw new IOException("Optiune alimentara invalida pentru intrebarea " + (i + 1) + ".");
                }
                FoodOption option = parseFoodOption(optionJson);
                if (option.foodId <= 0 || option.name.trim().isEmpty() || !foodIds.add(option.foodId)) {
                    throw new IOException("Optiunile intrebarii " + (i + 1) + " nu sunt valide.");
                }
                options.add(option);
            }

            int slotQuestionNumber = slotCounts.containsKey(mealSlot) ? slotCounts.get(mealSlot) + 1 : 1;
            slotCounts.put(mealSlot, slotQuestionNumber);
            questions.add(new Question(id, mealSlot, prompt, i + 1, slotQuestionNumber, options));
        }
        if (slotCounts.size() != 3
                || valueOrZero(slotCounts, "BREAKFAST") != 10
                || valueOrZero(slotCounts, "LUNCH") != 10
                || valueOrZero(slotCounts, "DINNER") != 10) {
            throw new IOException("Intrebarile nu sunt impartite in mod egal intre mese.");
        }
        return new Questionnaire(questions);
    }

    private static FoodOption parseFoodOption(JSONObject optionJson) throws IOException {
        long foodId = optionJson.optLong("foodId", -1L);
        String name = optionJson.optString("name", "");
        String category = optionJson.optString("category", "");
        String imageUrl = optionJson.isNull("imageUrl") ? null : optionJson.optString("imageUrl", "");
        if (imageUrl != null && imageUrl.trim().isEmpty()) imageUrl = null;
        JSONObject nutrientsJson = optionJson.optJSONObject("nutrients");
        if (nutrientsJson == null) {
            throw new IOException("Lipsesc valorile nutritionale pentru " + name + ".");
        }
        Nutrients nutrients = new Nutrients(
                readNutrient(nutrientsJson, "kcal"),
                readNutrient(nutrientsJson, "proteinG"),
                readNutrient(nutrientsJson, "carbsG"),
                readNutrient(nutrientsJson, "fatG"));
        return new FoodOption(foodId, name, category, imageUrl, nutrients);
    }

    private static double readNutrient(JSONObject nutrients, String key) throws IOException {
        double value = nutrients.optDouble(key, Double.NaN);
        if (Double.isNaN(value) || Double.isInfinite(value) || value < 0) {
            throw new IOException("Valoare nutrițională lipsă sau invalidă: " + key);
        }
        return value;
    }

    private static SavedAnswers parseSavedAnswers(JSONObject response) throws IOException {
        JSONArray answersJson = response.optJSONArray("answers");
        if (answersJson == null) {
            throw new IOException("Serverul nu a returnat starea preferintelor alimentare.");
        }
        Map<String, Long> answers = new HashMap<>();
        for (int i = 0; i < answersJson.length(); i++) {
            JSONObject answer = answersJson.optJSONObject(i);
            if (answer == null) {
                throw new IOException("Raspuns salvat invalid.");
            }
            String questionId = answer.optString("questionId", "");
            long foodId = answer.optLong("foodId", -1L);
            if (questionId.trim().isEmpty() || foodId <= 0 || answers.put(questionId, foodId) != null) {
                throw new IOException("Raspuns salvat invalid sau duplicat.");
            }
        }
        if (!answers.isEmpty() && answers.size() != 30) {
            throw new IOException("Setul de preferinte salvat este incomplet.");
        }
        return new SavedAnswers(answers, response.optJSONObject("classification"));
    }

    private static JSONObject buildAnswersBody(
            Questionnaire questionnaire,
            Map<String, Long> selections
    ) {
        if (questionnaire.questions.size() != 30 || selections.size() != 30) {
            throw new IllegalArgumentException("Selecteaza un aliment pentru fiecare dintre cele 30 de intrebari.");
        }
        JSONArray answers = new JSONArray();
        Set<String> validatedIds = new HashSet<>();
        for (Question question : questionnaire.questions) {
            Long selectedFoodId = selections.get(question.id);
            if (selectedFoodId == null || !validatedIds.add(question.id)) {
                throw new IllegalArgumentException("Lipseste selectia pentru intrebarea " + question.order + ".");
            }
            boolean belongsToQuestion = false;
            for (FoodOption option : question.options) {
                if (option.foodId == selectedFoodId) {
                    belongsToQuestion = true;
                    break;
                }
            }
            if (!belongsToQuestion) {
                throw new IllegalArgumentException("Alimentul selectat nu apartine intrebarii " + question.order + ".");
            }
            JSONObject answer = new JSONObject();
            try {
                answer.put("questionId", question.id);
                answer.put("foodId", selectedFoodId);
            } catch (JSONException e) {
                throw new IllegalArgumentException("Selectiile nu pot fi serializate.", e);
            }
            answers.put(answer);
        }
        JSONObject body = new JSONObject();
        try {
            body.put("answers", answers);
        } catch (JSONException e) {
            throw new IllegalArgumentException("Selectiile nu pot fi serializate.", e);
        }
        return body;
    }

    private static SaveResult parseSaveResult(JSONObject response) throws IOException {
        boolean saved = response.optBoolean("saved", false);
        int answeredCount = response.optInt("answeredCount", -1);
        if (!saved || answeredCount != 30) {
            throw new IOException("Serverul nu a confirmat salvarea tuturor preferintelor.");
        }
        return new SaveResult(saved, answeredCount, response.optJSONObject("classification"));
    }

    private static boolean isMealSlot(String mealSlot) {
        return "BREAKFAST".equals(mealSlot) || "LUNCH".equals(mealSlot) || "DINNER".equals(mealSlot);
    }

    private static int valueOrZero(Map<String, Integer> values, String key) {
        Integer value = values.get(key);
        return value == null ? 0 : value;
    }

    private interface Request<T> {
        T run() throws Exception;
    }

    public static final class Questionnaire {
        public final List<Question> questions;

        private Questionnaire(List<Question> questions) {
            this.questions = Collections.unmodifiableList(new ArrayList<>(questions));
        }
    }

    public static final class Question {
        public final String id;
        public final String mealSlot;
        public final String prompt;
        public final int order;
        public final int slotQuestionNumber;
        public final List<FoodOption> options;

        private Question(String id, String mealSlot, String prompt, int order,
                         int slotQuestionNumber, List<FoodOption> options) {
            this.id = id;
            this.mealSlot = mealSlot;
            this.prompt = prompt;
            this.order = order;
            this.slotQuestionNumber = slotQuestionNumber;
            this.options = Collections.unmodifiableList(new ArrayList<>(options));
        }
    }

    public static final class FoodOption {
        public final long foodId;
        public final String name;
        public final String category;
        public final String imageUrl;
        public final Nutrients nutrientsPer100g;

        private FoodOption(long foodId, String name, String category, String imageUrl, Nutrients nutrientsPer100g) {
            this.foodId = foodId;
            this.name = name;
            this.category = category;
            this.imageUrl = imageUrl;
            this.nutrientsPer100g = nutrientsPer100g;
        }
    }

    public static final class Nutrients {
        public final double kcal;
        public final double proteinG;
        public final double carbsG;
        public final double fatG;

        private Nutrients(double kcal, double proteinG, double carbsG, double fatG) {
            this.kcal = kcal;
            this.proteinG = proteinG;
            this.carbsG = carbsG;
            this.fatG = fatG;
        }
    }

    public static final class SavedAnswers {
        public final Map<String, Long> answers;
        public final JSONObject classification;

        private SavedAnswers(Map<String, Long> answers, JSONObject classification) {
            this.answers = Collections.unmodifiableMap(new HashMap<>(answers));
            this.classification = classification;
        }

        public boolean isComplete() {
            return answers.size() == 30;
        }
    }

    public static final class SaveResult {
        public final boolean saved;
        public final int answeredCount;
        public final JSONObject classification;

        private SaveResult(boolean saved, int answeredCount, JSONObject classification) {
            this.saved = saved;
            this.answeredCount = answeredCount;
            this.classification = classification;
        }
    }

    /** Cancellable handle for an in-flight authenticated API request. */
    public static final class Call {
        private final AtomicBoolean cancelled = new AtomicBoolean(false);
        private volatile Future<?> future;

        public void cancel() {
            cancelled.set(true);
            Future<?> running = future;
            if (running != null) running.cancel(true);
        }

        public boolean isCancelled() {
            return cancelled.get();
        }
    }
}
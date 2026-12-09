package ro.aifitness.coach;

import android.app.Activity;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Movie;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.card.MaterialCardView;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.util.ArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

public final class WorkoutActivity extends AppCompatActivity {
    private static final String[] WEEKDAYS = {
            "Luni", "Marți", "Miercuri", "Joi", "Vineri", "Sâmbătă", "Duminică"
    };
    private final ExecutorService images = Executors.newFixedThreadPool(3);
    private final ArrayList<Future<?>> requests = new ArrayList<>();
    private JSONObject week;
    private int dayIndex = -1;
    private int exerciseIndex = -1;
    private int pageVersion;
    private String owner;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        owner = getIntent().getStringExtra("owner");
        try {
            week = new JSONObject(getIntent().getStringExtra("week"));
        } catch (JSONException | NullPointerException e) {
            finish();
            return;
        }
        if (state != null) {
            dayIndex = state.getInt("day", -1);
            exerciseIndex = state.getInt("exercise", -1);
        }
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override public void handleOnBackPressed() { goBack(); }
        });
        if (currentAccount()) render(); else finish();
    }

    private boolean currentAccount() {
        return owner != null && owner.equals(LatestPlanStore.account(this));
    }

    @Override protected void onResume() {
        super.onResume();
        if (!currentAccount()) finish();
    }

    private void goBack() {
        if (exerciseIndex >= 0) exerciseIndex = -1;
        else if (dayIndex >= 0) dayIndex = -1;
        else { finish(); return; }
        render();
    }

    private void render() {
        cancelMedia();
        JSONArray days = week.optJSONArray("days");
        JSONObject day = days == null ? null : days.optJSONObject(dayIndex);
        JSONArray exercises = day == null ? null : day.optJSONArray("exercises");
        JSONObject exercise = exercises == null ? null : exercises.optJSONObject(exerciseIndex);
        String title = "Săptămâna " + week.optInt("week");
        String subtitle = week.optString("style");
        if (exercise != null) {
            title = exercise.optString("name");
            subtitle = dayLabel(day) + " · " + day.optString("title");
        } else if (day != null) {
            title = dayLabel(day);
            subtitle = day.optString("title");
        }
        LinearLayout page = ActivityUi.root(this, title, subtitle);
        ActivityUi.secondaryButton(this, page, "Înapoi").setOnClickListener(v -> goBack());
        page.addView(ActivityUi.space(this, 16));
        if (exercise != null) {
            showDetails(page, exercise);
        } else if (day != null) {
            if (day.optBoolean("rest")) page.addView(ActivityUi.text(this, "Zi de odihnă", 18, true));
            else for (int i = 0; exercises != null && i < exercises.length(); i++) {
                JSONObject entry = exercises.optJSONObject(i);
                if (entry != null) exerciseCard(page, entry, i);
            }
        } else if (days != null) {
            String category = getIntent().getStringExtra("bmiCategory");
            if (category != null && !category.isEmpty()) muted(page, "Categorie IMC: " + category);
            String level = getIntent().getStringExtra("level");
            String levelLabel = "BEGINNER".equals(level) ? "Începător" : "INTERMEDIATE".equals(level)
                    ? "Intermediar" : "ADVANCED".equals(level) ? "Avansat" : "";
            if (!levelLabel.isEmpty()) muted(page, "Nivel de antrenament: " + levelLabel);
            for (int i = 0; i < days.length(); i++) {
                int index = i;
                JSONObject entry = days.optJSONObject(i);
                if (entry != null) navigationCard(this, page, dayLabel(entry),
                        entry.optString("title"), () -> { dayIndex = index; render(); });
            }
        }
    }

    private static String dayLabel(JSONObject day) {
        return WEEKDAYS[day.optInt("day") - 1];
    }

    static void navigationCard(Activity a, LinearLayout parent, String title, String detail, Runnable open) {
        MaterialCardView card = ActivityUi.card(a);
        LinearLayout row = ActivityUi.row(a);
        int pad = ActivityUi.dp(a, 16);
        row.setPadding(pad, pad, pad, pad);
        LinearLayout labels = ActivityUi.column(a);
        labels.addView(ActivityUi.text(a, title, 18, true));
        TextView subtitle = ActivityUi.text(a, detail, 15, false);
        subtitle.setTextColor(ActivityUi.MUTED);
        labels.addView(subtitle);
        row.addView(labels, new LinearLayout.LayoutParams(0, -2, 1));
        TextView arrow = ActivityUi.text(a, "›", 28, false);
        arrow.setTextColor(ActivityUi.ACCENT);
        arrow.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        row.addView(arrow);
        card.addView(row);
        card.setContentDescription(title + ", " + detail);
        card.setFocusable(true);
        card.setOnClickListener(v -> open.run());
        addCard(a, parent, card);
    }

    private static void addCard(Activity a, LinearLayout parent, MaterialCardView card) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = ActivityUi.dp(a, 8);
        parent.addView(card, p);
    }

    private void exerciseCard(LinearLayout page, JSONObject exercise, int index) {
        MaterialCardView card = ActivityUi.card(this);
        LinearLayout body = ActivityUi.column(this);
        int pad = ActivityUi.dp(this, 16);
        body.setPadding(pad, pad, pad, pad);
        body.addView(ActivityUi.text(this, exercise.optString("name"), 20, true));
        muted(body, "Mușchi țintă: " + catalogLabel(exercise.optString("target")));
        showMedia(body, exercise, false);
        ActivityUi.secondaryButton(this, body, "Arată mai mult").setOnClickListener(v -> {
            exerciseIndex = index;
            render();
        });
        card.addView(body);
        addCard(this, page, card);
    }

    private void showDetails(LinearLayout page, JSONObject exercise) {
        showMedia(page, exercise, true);
        ActivityUi.section(this, page, "DOZAJ");
        page.addView(ActivityUi.text(this, exercise.optInt("sets") + " serii × "
                + exercise.optInt("reps") + " repetări", 20, true));
        muted(page, "Pauză între serii: " + exercise.optInt("restSeconds") + " secunde");
        ActivityUi.section(this, page, "EXERCIȚIU");
        muted(page, "Mușchi țintă: " + catalogLabel(exercise.optString("target")));
        muted(page, "Regiune: " + catalogLabel(exercise.optString("bodyPart")));
        muted(page, "Echipament: " + catalogLabel(exercise.optString("equipment")));
        String translated = exercise.isNull("instructionsRo") ? "" : exercise.optString("instructionsRo").trim();
        String instructions = translated.isEmpty() ? exercise.optString("instructions") : translated;
        if (!instructions.isEmpty()) {
            ActivityUi.section(this, page, translated.isEmpty() ? "INSTRUCȚIUNI DIN CATALOG (ENGLEZĂ)" : "EXECUȚIE");
            page.addView(ActivityUi.text(this, instructions, 16, false));
        }
    }

    private static String catalogLabel(String value) {
        return switch (value) {
            case "upper arms" -> "brațe";
            case "lower arms" -> "antebrațe";
            case "upper legs" -> "coapse";
            case "lower legs" -> "gambe";
            case "back" -> "spate";
            case "waist" -> "abdomen și talie";
            case "shoulders" -> "umeri";
            case "chest" -> "piept";
            case "body weight" -> "greutatea corpului";
            case "cable" -> "aparat cu cablu";
            case "dumbbell" -> "gantere";
            case "leverage machine" -> "aparat cu pârghii";
            case "sled machine" -> "aparat cu sanie";
            case "calves" -> "mușchii gambei";
            case "upper back" -> "musculatura superioară a spatelui";
            case "abs" -> "abdominali";
            case "quads" -> "cvadricepși";
            case "delts" -> "deltoizi";
            case "pectorals" -> "pectorali";
            case "glutes" -> "fesieri";
            case "adductors" -> "adductori";
            case "forearms" -> "mușchii antebrațului";
            default -> value;
        };
    }

    private void muted(LinearLayout body, String value) {
        TextView text = ActivityUi.text(this, value, 15, false);
        text.setTextColor(ActivityUi.MUTED);
        body.addView(text);
    }

    private void showMedia(LinearLayout body, JSONObject exercise, boolean animated) {
        MediaView view = new MediaView(this);
        view.setContentDescription((animated ? "Demonstrație: " : "Mușchi lucrați: ") + exercise.optString("name"));
        int size = ActivityUi.dp(this, animated ? 180 : 120);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(size, size);
        p.gravity = Gravity.CENTER_HORIZONTAL;
        p.topMargin = ActivityUi.dp(this, 8);
        body.addView(view, p);
        TextView status = ActivityUi.text(this, "Se încarcă ilustrația…", 13, false);
        body.addView(status);
        muted(body, exercise.optString("attribution"));
        int version = pageVersion;
        String path = exercise.optString(animated ? "gifUrl" : "imageUrl");
        requests.add(images.submit(() -> {
            try {
                byte[] bytes = WorkoutClient.media(this, path);
                Movie movie = animated ? Movie.decodeByteArray(bytes, 0, bytes.length) : null;
                Bitmap bitmap = animated ? null : BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
                if (movie == null && bitmap == null) throw new IOException("Format media invalid.");
                runOnUiThread(() -> {
                    if (version != pageVersion || isFinishing()) return;
                    status.setVisibility(View.GONE);
                    view.display(bitmap, movie);
                });
            } catch (IOException e) {
                runOnUiThread(() -> {
                    if (version != pageVersion || isFinishing()) return;
                    view.setVisibility(View.GONE);
                    status.setText(animated ? "Animația nu a putut fi încărcată." : "Ilustrația nu a putut fi încărcată.");
                });
            }
        }));
    }

    // Movie plays the catalogue's original GIF frames on all supported Android versions.
    @SuppressWarnings("deprecation")
    private static final class MediaView extends View {
        private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG);
        private final RectF bounds = new RectF();
        private Bitmap bitmap;
        private Movie movie;
        private long start;
        MediaView(Context context) { super(context); }
        void display(Bitmap frame, Movie animation) {
            bitmap = frame;
            movie = animation;
            start = SystemClock.uptimeMillis();
            if (movie != null) setLayerType(View.LAYER_TYPE_SOFTWARE, null);
            invalidate();
        }
        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            if (movie != null) {
                int duration = Math.max(1, movie.duration());
                movie.setTime((int) ((SystemClock.uptimeMillis() - start) % duration));
                canvas.save();
                canvas.scale((float) getWidth() / movie.width(), (float) getHeight() / movie.height());
                movie.draw(canvas, 0, 0, paint);
                canvas.restore();
                if (getWindowVisibility() == VISIBLE && isShown()) postInvalidateDelayed(32);
            } else if (bitmap != null) {
                bounds.set(0, 0, getWidth(), getHeight());
                canvas.drawBitmap(bitmap, null, bounds, paint);
            }
        }
    }

    private void cancelMedia() {
        pageVersion++;
        for (Future<?> request : requests) request.cancel(true);
        requests.clear();
    }
    @Override protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putInt("day", dayIndex);
        state.putInt("exercise", exerciseIndex);
    }
    @Override protected void onDestroy() {
        cancelMedia();
        images.shutdownNow();
        super.onDestroy();
    }
}

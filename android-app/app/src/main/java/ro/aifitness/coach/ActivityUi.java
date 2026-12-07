package ro.aifitness.coach;

import android.app.Activity;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.animation.ObjectAnimator;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ImageView;
import android.widget.ScrollView;
import android.widget.TextView;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.mikepenz.iconics.IconicsDrawable;

public final class ActivityUi {
    public static final int BG = Color.rgb(10, 10, 10);
    public static final int SURFACE = Color.rgb(24, 24, 24);
    public static final int SURFACE_RAISED = Color.rgb(34, 34, 34);
    public static final int TEXT = Color.rgb(245, 245, 245);
    public static final int MUTED = Color.rgb(166, 166, 166);
    public static final int ACCENT = Color.rgb(190, 242, 100);
    public static final int BORDER = Color.rgb(54, 54, 54);

    private ActivityUi() { }

    public static LinearLayout root(Activity activity, String title, String subtitle) {
        ScrollView scroll = new ScrollView(activity);
        scroll.setFillViewport(true);
        LinearLayout layout = column(activity);
        layout.setPadding(dp(activity, 22), dp(activity, 24), dp(activity, 22), dp(activity, 32));
        scroll.addView(layout);
        scroll.setBackgroundColor(BG);
        activity.setContentView(scroll);
        layout.addView(text(activity, title, 30, true));
        TextView sub = text(activity, subtitle, 15, false);
        sub.setTextColor(MUTED);
        sub.setPadding(0, dp(activity, 8), 0, dp(activity, 22));
        layout.addView(sub);
        return layout;
    }

    public static LinearLayout column(Activity a) {
        LinearLayout l = new LinearLayout(a);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    public static LinearLayout row(Activity a) {
        LinearLayout l = new LinearLayout(a);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    public static TextView text(Activity a, String value, int size, boolean bold) {
        TextView t = new TextView(a);
        t.setText(value);
        t.setTextSize(size);
        t.setTextColor(TEXT);
        if (bold) t.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return t;
    }

    public static MaterialCardView card(Activity a) {
        MaterialCardView card = new MaterialCardView(a);
        card.setRadius(dp(a, 18));
        card.setCardBackgroundColor(SURFACE);
        card.setStrokeColor(BORDER);
        card.setStrokeWidth(dp(a, 1));
        card.setCardElevation(0);
        card.setRippleColor(ColorStateList.valueOf(Color.rgb(52, 52, 52)));
        return card;
    }

    public static MaterialCardView choice(Activity a, String icon, String title, String detail, boolean selected) {
        LinearLayout inner = row(a);
        inner.setMinimumHeight(dp(a, 88));
        inner.setPadding(dp(a, 18), dp(a, 18), dp(a, 18), dp(a, 18));
        ImageView glyph = new ImageView(a);
        glyph.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        IconicsDrawable iconDrawable = new IconicsDrawable(a, icon);
        iconDrawable.setSizeXPx(dp(a, 26));
        iconDrawable.setSizeYPx(dp(a, 26));
        iconDrawable.setColorList(ColorStateList.valueOf(selected ? ACCENT : MUTED));
        glyph.setImageDrawable(iconDrawable);
        LinearLayout.LayoutParams gp = new LinearLayout.LayoutParams(dp(a, 38), dp(a, 40));
        inner.addView(glyph, gp);
        LinearLayout labels = column(a);
        labels.setPadding(dp(a, 12), 0, dp(a, 6), 0);
        labels.addView(text(a, title, 17, true));
        if (detail != null && !detail.trim().isEmpty()) {
            TextView d = text(a, detail, 14, false);
            d.setTextColor(MUTED);
            d.setPadding(0, dp(a, 3), 0, 0);
            labels.addView(d);
        }
        inner.addView(labels, new LinearLayout.LayoutParams(0, -2, 1));
        TextView mark = text(a, selected ? "●" : "○", 17, true);
        mark.setTextColor(selected ? ACCENT : MUTED);
        inner.addView(mark);
        MaterialCardView card = card(a);
        card.setCardBackgroundColor(selected ? SURFACE_RAISED : SURFACE);
        if (selected) card.setStrokeColor(ACCENT);
        card.addView(inner);
        card.setClickable(true);
        card.setFocusable(true);
        card.setMinimumHeight(dp(a, 88));
        card.setContentDescription(title + (detail == null || detail.trim().isEmpty() ? "" : ", " + detail) + (selected ? ", selectat" : ""));
        return card;
    }

    public static GenerationPanel generationPanel(Activity a) {
        return new GenerationPanel(a);
    }

    public static final class GenerationPanel {
        private final Activity activity;
        private final FrameLayout root;
        private final TextView stage, message, percentage;
        private final LinearProgressIndicator progress;
        private final ImageView food;
        private final ObjectAnimator slide;
        private final Handler handler = new Handler(Looper.getMainLooper());
        private final String[] foodIcons = {"faw-apple-alt", "faw-carrot", "faw-drumstick-bite", "faw-fish", "faw-bread-slice"};
        private int iconIndex = 0;
        private final Runnable cycleIcons = new Runnable() {
            @Override public void run() {
                if (root.getVisibility() != View.VISIBLE) return;
                showIcon(foodIcons[iconIndex++ % foodIcons.length]);
                handler.postDelayed(this, 1250);
            }
        };

        private GenerationPanel(Activity a) {
            activity = a;
            root = new FrameLayout(a);
            root.setBackgroundColor(BG);
            root.setClickable(true);
            root.setFocusable(true);
            root.setVisibility(View.GONE);

            MaterialCardView card = card(a);
            card.setCardBackgroundColor(SURFACE);
            LinearLayout body = column(a);
            body.setPadding(dp(a, 22), dp(a, 24), dp(a, 22), dp(a, 24));

            TextView eyebrow = text(a, "AI FITNESS COACH", 11, true);
            eyebrow.setLetterSpacing(.12f);
            eyebrow.setTextColor(ACCENT);
            body.addView(eyebrow);

            TextView title = text(a, "Pregătim meniul tău", 24, true);
            title.setPadding(0, dp(a, 9), 0, dp(a, 5));
            body.addView(title);
            TextView intro = text(a, "Punem cap la cap alegeri potrivite pentru obiectivul tău.", 14, false);
            intro.setTextColor(MUTED);
            body.addView(intro);

            FrameLayout foodTrack = new FrameLayout(a);
            foodTrack.setContentDescription("Iconițe cu alimente în mișcare");
            food = new ImageView(a);
            food.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
            FrameLayout.LayoutParams foodParams = new FrameLayout.LayoutParams(dp(a, 44), dp(a, 44), Gravity.CENTER);
            foodTrack.addView(food, foodParams);
            LinearLayout.LayoutParams trackParams = new LinearLayout.LayoutParams(-1, dp(a, 82));
            trackParams.topMargin = dp(a, 16);
            body.addView(foodTrack, trackParams);
            slide = ObjectAnimator.ofFloat(food, View.TRANSLATION_X, -dp(a, 86), dp(a, 86));
            slide.setDuration(1450);
            slide.setRepeatCount(ObjectAnimator.INFINITE);
            slide.setRepeatMode(ObjectAnimator.REVERSE);

            LinearLayout progressHeading = row(a);
            stage = text(a, "Se pregătește planul", 15, true);
            stage.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1));
            percentage = text(a, "0%", 15, true);
            percentage.setTextColor(ACCENT);
            progressHeading.addView(stage);
            progressHeading.addView(percentage);
            LinearLayout.LayoutParams ph = new LinearLayout.LayoutParams(-1, -2);
            ph.topMargin = dp(a, 4);
            body.addView(progressHeading, ph);

            progress = new LinearProgressIndicator(a);
            progress.setTrackColor(SURFACE_RAISED);
            progress.setIndicatorColor(ACCENT);
            progress.setTrackThickness(dp(a, 6));
            LinearLayout.LayoutParams barParams = new LinearLayout.LayoutParams(-1, dp(a, 6));
            barParams.topMargin = dp(a, 12);
            body.addView(progress, barParams);

            message = text(a, "Folosim profilul tău pentru a adapta mesele.", 13, false);
            message.setTextColor(MUTED);
            message.setMinHeight(dp(a, 40));
            message.setPadding(0, dp(a, 10), 0, 0);
            body.addView(message);

            card.addView(body);
            FrameLayout.LayoutParams cardParams = new FrameLayout.LayoutParams(-1, -2, Gravity.CENTER);
            cardParams.leftMargin = dp(a, 22);
            cardParams.rightMargin = dp(a, 22);
            root.addView(card, cardParams);
            showIcon(foodIcons[0]);
        }

        public View getView() { return root; }

        public void show() {
            root.setVisibility(View.VISIBLE);
            root.bringToFront();
            slide.start();
            handler.removeCallbacks(cycleIcons);
            handler.postDelayed(cycleIcons, 900);
        }

        public void update(int value, String stageText, String messageText) {
            int safeValue = Math.max(0, Math.min(100, value));
            progress.setProgressCompat(safeValue, true);
            percentage.setText(safeValue + "%");
            if (stageText != null && !stageText.trim().isEmpty()) stage.setText(prettyStage(stageText));
            if (messageText != null && !messageText.trim().isEmpty()) message.setText(messageText);
        }

        public void hide() {
            handler.removeCallbacks(cycleIcons);
            slide.cancel();
            root.setVisibility(View.GONE);
        }

        private String prettyStage(String raw) {
            if (raw == null || raw.trim().isEmpty()) return "Se pregătește planul";
            switch (raw.trim().toUpperCase(java.util.Locale.ROOT)) {
                case "QUEUED": return "În așteptare";
                case "PROCESSING": return "În lucru";
                case "CALCULATING_TARGETS": return "Calculăm reperele zilnice";
                case "SELECTING_FOODS": return "Alegem alimente din baza SQLite";
                case "GENERATING_GUIDANCE": return "Pregătim recomandările de exerciții";
                case "BUILDING_MEAL_PLAN": return "Construim mesele și porțiile";
                case "SAVING_PLAN": return "Salvăm planul";
                case "COMPLETED": return "Planul este gata";
                case "FAILED": return "Generarea a eșuat";
                default:
                    String normalized = raw.replace('_', ' ').replace('-', ' ').trim();
                    return Character.toUpperCase(normalized.charAt(0)) + normalized.substring(1).toLowerCase(java.util.Locale.getDefault());
            }
        }

        private void showIcon(String name) {
            IconicsDrawable drawable = new IconicsDrawable(activity, name);
            drawable.setSizeXPx(dp(activity, 34));
            drawable.setSizeYPx(dp(activity, 34));
            drawable.setColorList(ColorStateList.valueOf(ACCENT));
            food.setImageDrawable(drawable);
            food.setContentDescription("Aliment ilustrativ");
        }
    }

    public static TextInputEditText field(Activity a, LinearLayout parent, String label, String hint, int inputType) {
        TextInputLayout box = new TextInputLayout(a);
        box.setHint(label);
        box.setBoxBackgroundMode(TextInputLayout.BOX_BACKGROUND_OUTLINE);
        box.setBoxBackgroundColor(SURFACE);
        box.setBoxStrokeColorStateList(new ColorStateList(
                new int[][]{new int[]{android.R.attr.state_focused}, new int[]{android.R.attr.state_hovered}, new int[]{}},
                new int[]{ACCENT, ACCENT, BORDER}));
        box.setHintTextColor(new ColorStateList(
                new int[][]{new int[]{android.R.attr.state_focused}, new int[]{}},
                new int[]{ACCENT, MUTED}));
        box.setBoxCornerRadii(dp(a, 16), dp(a, 16), dp(a, 16), dp(a, 16));
        box.setBoxStrokeWidth(dp(a, 1));
        box.setBoxStrokeWidthFocused(dp(a, 2));
        TextInputEditText edit = new TextInputEditText(a);
        edit.setInputType(inputType);
        edit.setSingleLine(inputType != (android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE));
        edit.setHint(hint);
        edit.setTextColor(TEXT);
        edit.setHintTextColor(MUTED);
        edit.setTextSize(16);
        edit.setPadding(dp(a, 16), dp(a, 15), dp(a, 16), dp(a, 15));
        box.addView(edit);
        parent.addView(box, new LinearLayout.LayoutParams(-1, -2));
        parent.addView(space(a, 12));
        return edit;
    }

    public static MaterialButton button(Activity a, LinearLayout parent, String label) {
        MaterialButton button = new MaterialButton(a);
        button.setText(label);
        button.setTextSize(15);
        button.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        button.setCornerRadius(dp(a, 16));
        button.setInsetTop(0);
        button.setInsetBottom(0);
        button.setBackgroundTintList(ColorStateList.valueOf(ACCENT));
        button.setTextColor(Color.rgb(15, 15, 15));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, dp(a, 54));
        p.topMargin = dp(a, 8);
        parent.addView(button, p);
        return button;
    }

    public static MaterialButton secondaryButton(Activity a, LinearLayout parent, String label) {
        MaterialButton button = button(a, parent, label);
        button.setBackgroundTintList(ColorStateList.valueOf(SURFACE_RAISED));
        button.setTextColor(TEXT);
        return button;
    }

    public static TextView section(Activity a, LinearLayout parent, String label) {
        TextView t = text(a, label, 13, true);
        t.setLetterSpacing(.08f);
        t.setTextColor(MUTED);
        t.setPadding(0, dp(a, 16), 0, dp(a, 9));
        parent.addView(t);
        return t;
    }

    public static View space(Activity a, int heightDp) {
        View v = new View(a);
        v.setLayoutParams(new LinearLayout.LayoutParams(1, dp(a, heightDp)));
        return v;
    }

    public static int dp(Activity a, int value) {
        return (int) (value * a.getResources().getDisplayMetrics().density + .5f);
    }
}

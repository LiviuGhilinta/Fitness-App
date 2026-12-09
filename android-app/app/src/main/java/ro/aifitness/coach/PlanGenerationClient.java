package ro.aifitness.coach;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicBoolean;

/** Starts an asynchronous plan job and reports its progress while polling the backend. */
public final class PlanGenerationClient {
    private static final long POLL_INTERVAL_MS = 1_500L;
    private static final long MAX_JOB_DURATION_MS = 10 * 60 * 1_000L;
    private static final ExecutorService IO = Executors.newFixedThreadPool(2);
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private PlanGenerationClient() {}

    public interface Listener {
        /** Runs on the main thread. Stage is a backend status/stage such as PROCESSING or RETRIEVING_FOODS. */
        void onProgress(int percent, String stage, String message);

        /** Runs on the main thread with the completed plan object. */
        void onSuccess(JSONObject plan);

        /** Runs on the main thread with a user-displayable error. */
        void onError(String message);
    }

    /**
     * Starts plan generation for one or seven days. The supplied profile is copied and
     * periodDays is added to the copy. Network work runs in the background; all listener
     * callbacks are posted to the main thread.
     */
    public static Call generate(Context context, JSONObject profile, int periodDays, Listener listener) {
        if (context == null || profile == null || listener == null) {
            throw new IllegalArgumentException("Context, profilul si callback-ul sunt obligatorii.");
        }
        if (periodDays != 1 && periodDays != 7) {
            throw new IllegalArgumentException("Perioada planului trebuie sa fie de 1 sau 7 zile.");
        }

        Context appContext = context.getApplicationContext();
        JSONObject requestBody = copyWithPeriod(profile, periodDays);
        Call call = new Call();
        try {
            String token = ApiClient.sessionToken(appContext);
            call.future = IO.submit(() -> runJob(appContext, token, requestBody, listener, call));
        } catch (ApiClient.ApiException e) {
            notifyError(call, listener, e.getMessage());
        }
        return call;
    }

    private static JSONObject copyWithPeriod(JSONObject profile, int periodDays) {
        JSONObject body = new JSONObject();
        java.util.Iterator<String> keys = profile.keys();
        while (keys.hasNext()) {
            String key = keys.next();
            try {
                body.put(key, profile.get(key));
            } catch (JSONException e) {
                throw new IllegalArgumentException("Profilul nu poate fi serializat.", e);
            }
        }
        try {
            body.put("periodDays", periodDays);
        } catch (JSONException e) {
            throw new IllegalArgumentException("Nu am putut seta perioada planului.", e);
        }
        return body;
    }

    private static void runJob(Context context, String token, JSONObject requestBody, Listener listener, Call call) {
        long startedAt = System.currentTimeMillis();
        try {
            String planOwner = LatestPlanStore.account(token);
            JSONObject accepted = ApiClient.send(
                    context, "/api/plans/jobs", "POST", requestBody, token);
            if (accepted == null) throw new IOException("Backendul nu a returnat cererea de generare.");
            String jobId = accepted.optString("jobId", "");
            if (jobId.trim().isEmpty() || !jobId.matches("[A-Za-z0-9._-]+")) {
                throw new IOException("Backendul a creat o cerere fara un identificator valid.");
            }
            notifyProgress(call, listener, accepted);

            while (!call.isCancelled()) {
                String status = accepted.optString("status", "").toUpperCase(java.util.Locale.ROOT);
                if ("COMPLETED".equals(status)) {
                    JSONObject plan = accepted.optJSONObject("plan");
                    if (plan == null) {
                        throw new IOException("Generarea s-a incheiat, dar planul lipseste din raspuns.");
                    }
                    LatestPlanStore.save(context, planOwner, plan);
                    notifySuccess(call, listener, plan);
                    return;
                }
                if ("FAILED".equals(status)) {
                    String error = accepted.optString("error", "");
                    if (error.trim().isEmpty()) {
                        error = accepted.optString("message", "Generarea planului a esuat.");
                    }
                    notifyError(call, listener, error);
                    return;
                }
                if (!"QUEUED".equals(status) && !"PROCESSING".equals(status)) {
                    throw new IOException("Backendul a returnat o stare necunoscuta pentru plan.");
                }
                if (System.currentTimeMillis() - startedAt >= MAX_JOB_DURATION_MS) {
                    throw new IOException("Generarea planului a durat prea mult. Poti verifica istoricul mai tarziu.");
                }

                Thread.sleep(POLL_INTERVAL_MS);
                if (call.isCancelled()) {
                    return;
                }
                accepted = ApiClient.send(
                        context, "/api/plans/jobs/" + jobId, "GET", null, token);
                if (accepted == null) throw new IOException("Backendul nu a returnat starea generării.");
                notifyProgress(call, listener, accepted);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            if (!call.isCancelled()) {
                notifyError(call, listener, "Verificarea progresului a fost intrerupta.");
            }
        } catch (IOException e) {
            if (!call.isCancelled()) {
                String message = e.getMessage();
                notifyError(call, listener,
                        message == null || message.trim().isEmpty()
                                ? "Nu am putut genera planul. Incearca din nou."
                                : message);
            }
        }
    }

    private static void notifyProgress(Call call, Listener listener, JSONObject response) {
        int percent = response.optInt("progressPercent", 0);
        percent = Math.max(0, Math.min(100, percent));
        String stage = response.optString("stage", response.optString("status", ""));
        String message = response.optString("message", "");
        int progress = percent;
        MAIN.post(() -> {
            if (!call.isCancelled()) {
                listener.onProgress(progress, stage, message);
            }
        });
    }

    private static void notifySuccess(Call call, Listener listener, JSONObject plan) {
        MAIN.post(() -> {
            if (!call.isCancelled()) {
                listener.onSuccess(plan);
            }
        });
    }

    private static void notifyError(Call call, Listener listener, String message) {
        MAIN.post(() -> {
            if (!call.isCancelled()) {
                listener.onError(message);
            }
        });
    }

    /** Handle returned to the screen so it can stop polling when the request is no longer needed. */
    public static final class Call {
        private final AtomicBoolean cancelled = new AtomicBoolean(false);
        private volatile Future<?> future;

        public void cancel() {
            cancelled.set(true);
            Future<?> running = future;
            if (running != null) {
                running.cancel(true);
            }
        }

        public boolean isCancelled() {
            return cancelled.get();
        }
    }
}

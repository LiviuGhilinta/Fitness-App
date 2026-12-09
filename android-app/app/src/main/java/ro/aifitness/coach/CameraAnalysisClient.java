package ro.aifitness.coach;

import android.content.Context;

import org.json.JSONException;
import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.SocketTimeoutException;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/** Sends one JPEG frame for an authenticated, non-persisting body composition estimate. */
final class CameraAnalysisClient {
    private static final String ENDPOINT = "/api/body-composition/estimate";
    private static final int CONNECT_TIMEOUT_MS = 8_000;
    private static final int READ_TIMEOUT_MS = 105_000;
    private static final int MAX_IMAGE_BYTES = 5 * 1024 * 1024;

    private volatile HttpURLConnection activeConnection;
    private volatile boolean cancelled;

    void cancel() {
        cancelled = true;
        HttpURLConnection connection = activeConnection;
        if (connection != null) connection.disconnect();
    }

    Estimate estimate(Context context, String token, byte[] jpeg) throws IOException {
        if (jpeg == null || jpeg.length < 2) throw new IOException("Fotografia este goală sau invalidă.");
        if (jpeg.length > MAX_IMAGE_BYTES) throw new IOException("Fotografia este prea mare. Încearcă din nou.");
        if ((jpeg[0] & 0xff) != 0xff || (jpeg[1] & 0xff) != 0xd8) {
            throw new IOException("Fotografia trebuie trimisă în format JPEG.");
        }

        if (!token.equals(ApiClient.sessionToken(context))) throw new IOException("Sesiunea s-a schimbat.");
        HttpURLConnection connection = null;
        try {
            String base = ApiClient.BASE.endsWith("/")
                    ? ApiClient.BASE.substring(0, ApiClient.BASE.length() - 1) : ApiClient.BASE;
            connection = (HttpURLConnection) new URL(base + ENDPOINT).openConnection();
            activeConnection = connection;
            if (cancelled) throw new IOException("Analiza a fost anulată.");
            connection.setRequestMethod("POST");
            connection.setConnectTimeout(CONNECT_TIMEOUT_MS);
            connection.setReadTimeout(READ_TIMEOUT_MS);
            connection.setUseCaches(false);
            connection.setInstanceFollowRedirects(false);
            connection.setDoOutput(true);
            connection.setRequestProperty("Authorization", "Bearer " + token);
            connection.setRequestProperty("Accept", "application/json");
            connection.setRequestProperty("Content-Type", "image/jpeg");
            connection.setFixedLengthStreamingMode(jpeg.length);
            try (OutputStream output = connection.getOutputStream()) {
                if (cancelled || !token.equals(ApiClient.sessionToken(context))) {
                    throw new IOException("Analiza a fost anulată.");
                }
                output.write(jpeg);
            } finally {
                java.util.Arrays.fill(jpeg, (byte) 0);
            }

            int status = connection.getResponseCode();
            if (status == HttpURLConnection.HTTP_UNAUTHORIZED) {
                TokenStore.clearIfCurrent(context, token);
                throw new ApiClient.ApiException(status, "Sesiunea a expirat. Autentifică-te din nou.");
            }
            if (status == HttpURLConnection.HTTP_UNAVAILABLE) {
                throw new VisionModelUnavailableException(
                        "Serviciul de analiză vizuală este indisponibil. Încearcă mai târziu.");
            }
            if (status == 422) throw retake();
            if (status < 200 || status >= 300) {
                String error = readText(connection.getErrorStream());
                throw new ApiClient.ApiException(status, errorMessage(error, status));
            }

            String response = readText(connection.getInputStream());
            if (response.trim().isEmpty()) throw new IOException("Serverul nu a returnat rezultatul analizei.");
            try {
                return Estimate.fromJson(new JSONObject(response));
            } catch (JSONException e) {
                throw new IOException("Serverul a returnat un rezultat de analiză invalid.", e);
            }
        } catch (SocketTimeoutException e) {
            throw new IOException("Analiza a durat prea mult. Încearcă din nou.", e);
        } finally {
            if (connection != null) connection.disconnect();
            activeConnection = null;
        }
    }

    private static ApiClient.ApiException retake() {
        return new ApiClient.ApiException(422, "Refă fotografia într-un loc bine luminat, cu întregul corp vizibil, de la cap până la picioare.");
    }

    private static String readText(InputStream input) throws IOException {
        if (input == null) return "";
        try (InputStream stream = input; ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[4096];
            int count;
            while ((count = stream.read(buffer)) != -1) {
                output.write(buffer, 0, count);
                if (output.size() > 256 * 1024) throw new IOException("Răspunsul analizei este prea mare.");
            }
            return new String(output.toByteArray(), StandardCharsets.UTF_8);
        }
    }

    private static String errorMessage(String response, int status) {
        if (response != null && !response.trim().isEmpty()) {
            try {
                JSONObject problem = new JSONObject(response);
                String message = problem.optString("detail",
                        problem.optString("message", problem.optString("error", "")));
                if (!message.trim().isEmpty()) return message;
            } catch (JSONException ignored) {
                // Fall through to the status-specific message.
            }
        }
        if (status == 413) return "Fotografia este prea mare. Încearcă din nou.";
        if (status == 415) return "Serverul nu acceptă formatul fotografiei.";
        return status >= 500 ? "Backendul a întâmpinat o eroare (" + status + ")."
                : "Analiza fotografiei a eșuat (" + status + ").";
    }

    static final class Estimate {
        final double bodyFatPercentage;
        final String category;
        final double confidence;
        final String method;
        final List<String> limitations;

        private Estimate(double bodyFatPercentage, String category, double confidence,
                         String method, List<String> limitations) {
            this.bodyFatPercentage = bodyFatPercentage;
            this.category = category;
            this.confidence = confidence;
            this.method = method;
            this.limitations = Collections.unmodifiableList(new ArrayList<>(limitations));
        }

        private static Estimate fromJson(JSONObject json) throws JSONException, IOException {
            double percentage = json.optDouble("bodyFatPercentage", Double.NaN);
            double confidence = json.optDouble("confidence", Double.NaN);
            String category = json.optString("category", "").trim();
            String method = json.optString("method", "").trim();
            if (Double.isNaN(percentage) || percentage < 0 || percentage > 100
                    || Double.isNaN(confidence) || confidence < 0 || confidence > 1
                    || category.isEmpty() || method.isEmpty()) {
                throw new IOException("Serverul a returnat un rezultat de analiză incomplet.");
            }
            List<String> limitations = new ArrayList<>();
            if (confidence < .25) throw retake();
            Object rawLimitations = json.opt("limitations");
            if (rawLimitations instanceof JSONArray) {
                JSONArray values = (JSONArray) rawLimitations;
                for (int i = 0; i < values.length(); i++) {
                    String value = values.optString(i, "").trim();
                    if (!value.isEmpty()) limitations.add(value);
                }
            } else if (rawLimitations instanceof String && !((String) rawLimitations).trim().isEmpty()) {
                limitations.add(((String) rawLimitations).trim());
            }
            return new Estimate(percentage, category, confidence, method, limitations);
        }
    }

    static final class VisionModelUnavailableException extends IOException {
        VisionModelUnavailableException(String message) { super(message); }
    }
}

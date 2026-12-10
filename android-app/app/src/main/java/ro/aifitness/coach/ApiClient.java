package ro.aifitness.coach;

import android.content.Context;
import org.json.JSONException;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;
import java.net.URL;
import java.nio.charset.StandardCharsets;

public final class ApiClient {
    public static final String BASE = BuildConfig.API_BASE_URL;
    private static final int CONNECT_TIMEOUT_MS = 8_000;
    private static final int DEFAULT_READ_TIMEOUT_MS = 25_000;
    private static final int PLAN_READ_TIMEOUT_MS = 180_000;

    private ApiClient() {}

    /**
     * Shared request contract:
     * POST /api/auth/register, POST /api/auth/login
     * GET/PUT /api/profile
     * POST /api/plans/generate, GET /api/plans
     */
    public static JSONObject request(
            Context context,
            String path,
            String method,
            JSONObject body,
            boolean authenticated
    ) throws IOException {
        String token = authenticated ? sessionToken(context) : null;
        JSONObject result = send(context, path, method, body, token);
        return result == null ? new JSONObject() : result;
    }

    static String sessionToken(Context context) throws ApiException {
        try {
            String token = TokenStore.read(context);
            if (token != null && !token.trim().isEmpty()) return token;
        } catch (java.security.GeneralSecurityException ignored) {
            // TokenStore clears a session it cannot decrypt.
        }
        throw new ApiException(401, "Sesiune expirată. Autentifică-te din nou.");
    }

    // Bind all requests in an operation to the session that started it.
    static JSONObject send(Context context, String path, String method, JSONObject body, String token)
            throws IOException {
        HttpURLConnection connection = null;
        try {
            connection = open(path, method, token, "application/json");

            if (body != null) {
                connection.setDoOutput(true);
                connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
                byte[] payload = body.toString().getBytes(StandardCharsets.UTF_8);
                connection.setFixedLengthStreamingMode(payload.length);
                try (OutputStream output = connection.getOutputStream()) {
                    output.write(payload);
                }
            }

            int status = checkStatus(context, connection, token);
            if (status == HttpURLConnection.HTTP_NO_CONTENT) return null;
            String responseText = readText(connection.getInputStream());
            if (responseText.trim().isEmpty()) {
                return new JSONObject();
            }
            try {
                return new JSONObject(responseText);
            } catch (JSONException e) {
                throw new IOException("Serverul a returnat un răspuns JSON invalid.", e);
            }
        } catch (SocketTimeoutException e) {
            String message = isGeneration(path)
                    ? "Generarea planului a durat prea mult. Încearcă din nou."
                    : "Serverul nu a răspuns la timp. Încearcă din nou.";
            throw new IOException(message, e);
        } catch (UnknownHostException e) {
            throw new IOException("Nu găsesc serverul. Verifică dacă backendul rulează și adresa API.", e);
        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }
    }

    private static HttpURLConnection open(String path, String method, String token, String accept)
            throws IOException {
        HttpURLConnection connection = (HttpURLConnection) new URL(BASE + path).openConnection();
        connection.setRequestMethod(method);
        connection.setConnectTimeout(CONNECT_TIMEOUT_MS);
        connection.setReadTimeout(isGeneration(path)
                ? PLAN_READ_TIMEOUT_MS : DEFAULT_READ_TIMEOUT_MS);
        connection.setUseCaches(false);
        connection.setInstanceFollowRedirects(false);
        connection.setRequestProperty("Accept", accept);
        if (token != null) connection.setRequestProperty("Authorization", "Bearer " + token);
        return connection;
    }

    private static boolean isGeneration(String path) {
        return path.startsWith("/api/plans/generate") || path.equals("/api/workouts/generate");
    }

    private static int checkStatus(Context context, HttpURLConnection connection, String token)
            throws IOException {
        int status = connection.getResponseCode();
        if (status >= 200 && status < 300) return status;
        if (status == HttpURLConnection.HTTP_UNAUTHORIZED && token != null) {
            TokenStore.clearIfCurrent(context, token);
        }
        throw new ApiException(status, messageFor(readText(connection.getErrorStream()), status));
    }

    static byte[] image(Context context, String path) throws IOException {
        String token = sessionToken(context);
        HttpURLConnection connection = open(path, "GET", token, "image/jpeg, image/gif");
        try {
            checkStatus(context, connection, token);
            try (InputStream input = connection.getInputStream();
                 ByteArrayOutputStream output = new ByteArrayOutputStream()) {
                byte[] buffer = new byte[8192];
                int count;
                while ((count = input.read(buffer)) != -1) {
                    if (output.size() + count > 2 * 1024 * 1024) {
                        throw new IOException("Fișierul media este prea mare.");
                    }
                    output.write(buffer, 0, count);
                }
                if (output.size() == 0) throw new IOException("Fișierul media este gol.");
                return output.toByteArray();
            }
        } finally {
            connection.disconnect();
        }
    }

    private static String readText(InputStream input) throws IOException {
        if (input == null) {
            return "";
        }
        try (InputStream stream = input;
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[4096];
            int count;
            while ((count = stream.read(buffer)) != -1) {
                output.write(buffer, 0, count);
            }
            return new String(output.toByteArray(), StandardCharsets.UTF_8);
        }
    }

    private static String messageFor(String responseBody, int status) {
        if (!responseBody.trim().isEmpty()) {
            try {
                JSONObject problem = new JSONObject(responseBody);
                String message = problem.optString("error",
                        problem.optString("detail", problem.optString("message", "")));
                if (!message.trim().isEmpty()) {
                    return message;
                }
            } catch (JSONException ignored) {
                // Use the status-specific message below for non-JSON responses.
            }
        }
        switch (status) {
            case 400: return "Datele profilului nu sunt valide. Verifică răspunsurile.";
            case 401: return "Emailul, parola sau sesiunea nu sunt valide.";
            case 403: return "Nu ai permisiunea pentru această acțiune.";
            case 404: return "Resursa nu a fost găsită.";
            case 409: return "Există deja un cont cu aceste date.";
            case 429: return "Prea multe cereri. Așteaptă puțin și încearcă din nou.";
            default:
                return status >= 500
                        ? "Backendul a întâmpinat o eroare (" + status + ")."
                        : "Cererea a eșuat (" + status + ").";
        }
    }

    public static final class ApiException extends IOException {
        private final int statusCode;

        public ApiException(int statusCode, String message) {
            super(message);
            this.statusCode = statusCode;
        }

        public int getStatusCode() {
            return statusCode;
        }
    }
}

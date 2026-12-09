package ro.aifitness.coach;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.util.regex.Pattern;

/** Blocking requests for the workout screens' background executors. */
final class WorkoutClient {
    private static final String WORKOUTS = "/api/workouts";
    private static final Pattern MEDIA_PATH = Pattern.compile("/api/workouts/media/[0-9]{4}/(image|gif)");

    private WorkoutClient() {}

    static JSONObject latest(Context context, String owner) throws IOException {
        return request(context, owner, "/latest", "GET");
    }

    static JSONObject generate(Context context, String owner) throws IOException {
        return request(context, owner, "/generate", "POST");
    }

    private static JSONObject request(Context context, String owner, String path, String method)
            throws IOException {
        String token = ApiClient.sessionToken(context);
        if (owner == null || !owner.equals(LatestPlanStore.account(token))) {
            throw new IOException("Contul activ s-a schimbat.");
        }
        JSONObject workout = ApiClient.send(context, WORKOUTS + path, method, null, token);
        if (workout == null && method.equals("GET")) return null;
        if (workout == null) throw new IOException("Serverul nu a returnat antrenamentul generat.");
        try {
            JSONArray weeks = workout.getJSONArray("weeks");
            if (workout.getString("id").isEmpty() || weeks.length() != 2) throw incomplete();
            for (int w = 0; w < weeks.length(); w++) {
                JSONObject week = weeks.getJSONObject(w);
                JSONArray days = week.getJSONArray("days");
                if (week.getInt("week") != w + 1 || days.length() != 7) throw incomplete();
                for (int d = 0; d < days.length(); d++) {
                    JSONObject day = days.getJSONObject(d);
                    if (day.getInt("day") != d + 1 || day.optJSONArray("exercises") == null) throw incomplete();
                }
            }
        } catch (JSONException e) {
            throw new IOException("Formatul antrenamentului este invalid.", e);
        }
        return workout;
    }

    private static IOException incomplete() {
        return new IOException("Serverul a returnat un program de antrenament incomplet.");
    }

    static byte[] media(Context context, String relativePath) throws IOException {
        if (relativePath == null || !MEDIA_PATH.matcher(relativePath).matches()) {
            throw new IOException("Adresa ilustrației exercițiului este invalidă.");
        }
        return ApiClient.image(context, relativePath);
    }
}

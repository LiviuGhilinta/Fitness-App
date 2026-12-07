package ro.aifitness.coach;

import android.content.Context;
import android.util.Base64;

import org.json.JSONException;
import org.json.JSONObject;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;

final class LatestPlanStore {
    private static final String FILE = "latest_meal_plans";

    private LatestPlanStore() {}

    // The subject only identifies the local cache. API authentication stays with ApiClient.
    static String account(Context context) {
        try {
            String jwt = TokenStore.read(context);
            if (jwt == null) return null;
            String[] parts = jwt.split("\\.");
            if (parts.length != 3) return null;
            byte[] payload = Base64.decode(parts[1], Base64.URL_SAFE | Base64.NO_WRAP | Base64.NO_PADDING);
            String owner = new JSONObject(new String(payload, StandardCharsets.UTF_8)).getString("sub");
            return owner.isEmpty() ? null : owner;
        } catch (GeneralSecurityException | IllegalArgumentException | JSONException e) {
            return null;
        }
    }

    static void save(Context context, String owner, JSONObject plan) {
        if (owner == null || plan.optJSONArray("mealPlan") == null) return;
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit()
                .putString(owner, plan.toString()).apply();
    }

    static JSONObject read(Context context) {
        String owner = account(context);
        if (owner == null) return null;
        String raw = context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getString(owner, null);
        if (raw == null) return null;
        try {
            return new JSONObject(raw);
        } catch (JSONException e) {
            return null;
        }
    }
}

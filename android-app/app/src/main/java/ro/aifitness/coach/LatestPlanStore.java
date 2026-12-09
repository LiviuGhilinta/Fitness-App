package ro.aifitness.coach;

import android.content.Context;
import android.util.Base64;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;

final class LatestPlanStore {
    private static final String FILE = "latest_meal_plans";

    private LatestPlanStore() {}

    // The subject only identifies the local cache. API authentication stays with ApiClient.
    static String account(Context context) {
        try {
            return account(TokenStore.read(context));
        } catch (GeneralSecurityException e) {
            return null;
        }
    }

    static String account(String jwt) {
        if (jwt == null) return null;
        try {
            String[] parts = jwt.split("\\.");
            if (parts.length != 3) return null;
            byte[] payload = Base64.decode(parts[1], Base64.URL_SAFE | Base64.NO_WRAP | Base64.NO_PADDING);
            String owner = new JSONObject(new String(payload, StandardCharsets.UTF_8)).getString("sub");
            return owner.isEmpty() ? null : owner;
        } catch (IllegalArgumentException | JSONException e) {
            return null;
        }
    }

    static synchronized void save(Context context, String owner, JSONObject plan) {
        if (owner == null || plan.optJSONArray("mealPlan") == null) return;
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit()
                .putString(owner, plan.toString()).apply();
    }

    static JSONObject read(Context context) {
        return read(context, account(context));
    }

    private static JSONObject read(Context context, String owner) {
        if (owner == null) return null;
        String raw = context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getString(owner, null);
        if (raw == null) return null;
        try {
            return new JSONObject(raw);
        } catch (JSONException e) {
            return null;
        }
    }

    static JSONObject refresh(Context context, String expectedOwner) throws IOException {
        String token = ApiClient.sessionToken(context);
        if (expectedOwner == null || !expectedOwner.equals(account(token))) {
            throw new IOException("Contul activ s-a schimbat.");
        }
        JSONObject before = read(context, expectedOwner);
        JSONObject remote = ApiClient.send(context, "/api/plans/latest", "GET", null, token);
        if (remote != null && (remote.optJSONArray("mealPlan") == null || remote.optString("id").isEmpty())) {
            throw new IOException("Serverul a returnat un plan incomplet.");
        }
        synchronized (LatestPlanStore.class) {
            JSONObject current = read(context, expectedOwner);
            // Keep legacy local details on 204 and preserve a plan saved during the request.
            if (remote == null || !java.util.Objects.equals(planId(before), planId(current))) return current;
            save(context, expectedOwner, remote);
            return remote;
        }
    }

    private static String planId(JSONObject plan) {
        return plan == null ? null : plan.optString("id");
    }
}

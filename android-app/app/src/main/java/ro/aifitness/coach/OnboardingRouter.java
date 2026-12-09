package ro.aifitness.coach;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.IOException;

/** Resolves the next required setup step for the authenticated account. */
final class OnboardingRouter {
    enum Step { PROFILE, PREFERENCES, HOME }

    private OnboardingRouter() {}

    static Step next(Context context) throws IOException {
        try {
            ApiClient.request(context, "/api/profile", "GET", null, true);
        } catch (ApiClient.ApiException e) {
            if (e.getStatusCode() == 404) return Step.PROFILE;
            throw e;
        }

        JSONObject saved = ApiClient.request(context, "/api/food-preferences/answers", "GET", null, true);
        JSONArray answers = saved.optJSONArray("answers");
        return answers != null && answers.length() == 30 ? Step.HOME : Step.PREFERENCES;
    }
}

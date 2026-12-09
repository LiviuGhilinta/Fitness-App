package ro.aifitness.coach;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import ro.aifitness.coach.entity.PlanEntity;
import ro.aifitness.coach.repository.PlanRepository;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.datasource.url=jdbc:h2:mem:latest_test;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE",
        "app.ollama-base-url=http://127.0.0.1:1",
        "app.foods-db-path=./data/foods.sqlite"
})
class LatestPlanTest {
    @LocalServerPort int port;
    @Autowired ObjectMapper json;
    @Autowired PlanRepository plans;

    @Test
    void restoresTheGeneratedWeekAfterLoginAndIsolatesLegacyAndEmptyAccounts() throws Exception {
        String alice = account("alice@example.test", true);
        String bob = account("bob@example.test", true);
        assertEquals(204, request("GET", "/plans/latest", bob, null).statusCode());
        plans.save(new PlanEntity("bob@example.test", "Rezumat vechi", 23, 2000, "MAINTAIN"));

        String input = """
                {"age":30,"sex":"M","heightCm":180,"weightKg":75,"activity":"MODERATE","goal":"MAINTAIN",
                 "daysPerWeek":3,"minutesPerSession":45,"equipment":"GYM","diet":"NONE","periodDays":7}
                """;
        JsonNode job = body(request("POST", "/plans/jobs", alice, input), 202);
        String path = "/plans/jobs/" + job.get("jobId").asString();
        long deadline = System.nanoTime() + Duration.ofSeconds(30).toNanos();
        while (!"COMPLETED".equals(job.get("status").asString())) {
            assertNotEquals("FAILED", job.get("status").asString(), job::toString);
            assertTrue(System.nanoTime() < deadline, "Plan generation timed out");
            Thread.sleep(100);
            job = body(request("GET", path, alice, null), 200);
        }
        JsonNode generated = job.get("plan");
        assertEquals(7, generated.get("mealPlan").size());
        assertEquals(7, generated.get("dailyTotals").size());

        String freshLogin = account("alice@example.test", false);
        assertEquals(generated, body(request("GET", "/plans/latest", freshLogin, null), 200));
        assertEquals(1, body(request("GET", "/plans", freshLogin, null), 200).get("items").size());

        String bobLogin = account("bob@example.test", false);
        var latest = request("GET", "/plans/latest", bobLogin, null);
        assertEquals(204, latest.statusCode());
        assertTrue(latest.body().isEmpty());
        JsonNode legacy = body(request("GET", "/plans", bobLogin, null), 200).get("items");
        assertEquals(1, legacy.size());
        assertNull(legacy.get(0).get("mealPlan"));
        assertEquals(401, request("GET", "/plans/latest", "invalid", null).statusCode());
    }

    private String account(String email, boolean register) throws Exception {
        String details = register ? ",\"displayName\":\"Plan Test\"" : "";
        String credentials = "{\"email\":\"" + email + "\",\"password\":\"sample-pass-123\"" + details + "}";
        return body(request("POST", register ? "/auth/register" : "/auth/login", null, credentials), 200)
                .get("accessToken").asString();
    }

    private JsonNode body(HttpResponse<String> response, int status) {
        assertEquals(status, response.statusCode(), response::body);
        return json.readTree(response.body());
    }

    private HttpResponse<String> request(String method, String path, String token, String payload) throws Exception {
        var request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/api" + path))
                .header("Accept", "application/json").timeout(Duration.ofSeconds(15));
        if (token != null) request.header("Authorization", "Bearer " + token);
        if (payload != null) request.header("Content-Type", "application/json");
        request.method(method, payload == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(payload));
        return HttpClient.newHttpClient().send(request.build(), HttpResponse.BodyHandlers.ofString());
    }
}

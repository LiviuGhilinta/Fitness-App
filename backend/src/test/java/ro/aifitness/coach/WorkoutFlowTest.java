package ro.aifitness.coach;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties =
        "spring.datasource.url=jdbc:h2:mem:workout_flow;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE")
class WorkoutFlowTest {
    private static HttpServer model;
    private static final AtomicInteger calls = new AtomicInteger();
    private static final String PROFILE = """
            {"age":42,"sex":"F","heightCm":165,"weightKg":76.5,"activity":"MODERATE","goal":"LOSE",
             "daysPerWeek":3,"minutesPerSession":30,"equipment":"BODYWEIGHT","diet":"NONE",
             "limitations":"dureri de genunchi"}
            """;

    @LocalServerPort int port;
    @Autowired ObjectMapper json;
    private final HttpClient http = HttpClient.newHttpClient();

    @DynamicPropertySource
    static void configureModel(DynamicPropertyRegistry properties) throws IOException {
        model = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        model.createContext("/api/generate", exchange -> {
            String prompt = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            calls.incrementAndGet();
            // Mix an invented ID, the real leg press, and an eligible catalogue entry.
            String suggestion = prompt.contains("availableStyles")
                    ? "{\"bmiCategory\":\"Supraponderal\",\"level\":\"BEGINNER\",\"styles\":[\"FULL_BODY\",\"FULL_BODY\"]}"
                    : "{\"days\":[{\"week\":1,\"day\":1,\"ids\":[\"9999\",\"0739\",\"1769\"]}]}";
            byte[] body = new ObjectMapper().writeValueAsBytes(java.util.Map.of("response", suggestion));
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, body.length);
            try (var out = exchange.getResponseBody()) { out.write(body); }
        });
        model.start();
        properties.add("app.ollama-base-url", () -> "http://127.0.0.1:" + model.getAddress().getPort());
    }

    @AfterAll static void stopModel() { if (model != null) model.stop(0); }

    @Test
    void generatesTwoWeeksForP05AndChecksMediaAccountAndProfileBoundaries() throws Exception {
        String owner = register("p05@example.test");
        String other = register("other@example.test");
        assertEquals(204, request("GET", "/workouts/latest", owner, null).statusCode());
        assertEquals(404, request("POST", "/workouts/generate", owner, null).statusCode());
        expect(request("PUT", "/profile", owner, PROFILE), 200);
        JsonNode plan = expect(request("POST", "/workouts/generate", owner, null), 200);
        assertTrue(calls.get() >= 2, "Classification and exercise selection both call Ollama");
        assertEquals("Supraponderal", plan.path("bmiCategory").asString());
        assertEquals(2, plan.path("weeks").size());
        JsonNode first = null;
        int weekNumber = 0;
        for (var week : plan.path("weeks")) {
            assertEquals(++weekNumber, week.path("week").asInt());
            assertFalse(week.path("style").asString().isBlank());
            assertEquals(7, week.path("days").size());
            int sessions = 0;
            int weekday = 0;
            for (var day : week.path("days")) {
                assertEquals(++weekday, day.path("day").asInt());
                if (day.path("rest").asBoolean()) {
                    assertEquals(0, day.path("exercises").size());
                    continue;
                }
                sessions++;
                assertTrue(day.path("exercises").size() > 0);
                for (var exercise : day.path("exercises")) {
                    assertNotEquals("9999", exercise.path("id").asString());
                    assertNotEquals("0739", exercise.path("id").asString());
                    assertFalse(java.util.Set.of("0739","1760","2368").contains(exercise.path("id").asString()),
                            "Higher BMI plans exclude high knee-load exercises");
                    assertEquals("body weight", exercise.path("equipment").asString());
                    assertFalse(exercise.path("instructions").asString().isBlank());
                    if (first == null) first = exercise;
                }
            }
            assertEquals(3, sessions);
        }
        assertNotNull(first);
        assertEquals("1769", first.path("id").asString(), "Keep the model's valid selection");
        for (String key : new String[]{"imageUrl", "gifUrl"}) {
            var path = first.path(key).asString().substring("/api".length());
            var response = request("GET", path, owner, null);
            assertEquals(200, response.statusCode());
            assertTrue(response.body().length > 100);
            if (key.equals("gifUrl")) {
                assertEquals("GIF", new String(response.body(), 0, 3, StandardCharsets.US_ASCII));
            } else {
                assertEquals(0xff, Byte.toUnsignedInt(response.body()[0]));
                assertEquals(0xd8, Byte.toUnsignedInt(response.body()[1]));
            }
            assertEquals(401, request("GET", path, "invalid", null).statusCode());
        }
        assertEquals(plan, expect(request("GET", "/workouts/latest", owner, null), 200));
        assertEquals(204, request("GET", "/workouts/latest", other, null).statusCode());
        // Even when all gym equipment is available, the model cannot reintroduce a leg press.
        expect(request("PUT", "/profile", owner, PROFILE.replace("BODYWEIGHT", "GYM")), 200);
        assertEquals(204, request("GET", "/workouts/latest", owner, null).statusCode());
        JsonNode gym = expect(request("POST", "/workouts/generate", owner, null), 200);
        for (var week : gym.path("weeks")) for (var day : week.path("days")) {
            for (var exercise : day.path("exercises")) assertNotEquals("0739", exercise.path("id").asString());
        }
        expect(request("PUT", "/profile", owner, PROFILE.replace("genunchi", "genunchi și fractură recentă")), 200);
        assertEquals(400, request("POST", "/workouts/generate", owner, null).statusCode());
        assertEquals(204, request("GET", "/workouts/latest", owner, null).statusCode());
    }

    private String register(String email) throws Exception {
        String body = json.writeValueAsString(java.util.Map.of("email", email, "displayName", "Workout test",
                "password", "test-password-123"));
        return expect(request("POST", "/auth/register", null, body), 200).path("accessToken").asString();
    }

    private JsonNode expect(HttpResponse<byte[]> response, int status) {
        assertEquals(status, response.statusCode(), () -> new String(response.body(), StandardCharsets.UTF_8));
        return json.readTree(response.body());
    }

    private HttpResponse<byte[]> request(String method, String path, String token, String payload) throws Exception {
        var req = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/api" + path))
                .timeout(Duration.ofSeconds(30)).header("Accept", "*/*");
        if (token != null) req.header("Authorization", "Bearer " + token);
        if (payload != null) req.header("Content-Type", "application/json");
        req.method(method, payload == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(payload));
        return http.send(req.build(), HttpResponse.BodyHandlers.ofByteArray());
    }
}

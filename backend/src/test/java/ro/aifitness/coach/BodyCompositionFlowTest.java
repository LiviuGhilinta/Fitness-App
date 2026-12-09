package ro.aifitness.coach;

import com.sun.net.httpserver.HttpServer;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import javax.imageio.ImageIO;
import javax.imageio.stream.MemoryCacheImageOutputStream;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import ro.aifitness.coach.service.ProfileService;
import ro.aifitness.coach.service.impl.BodyCompositionServiceImpl;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties =
        "spring.datasource.url=jdbc:h2:mem:body_composition_flow;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE")
class BodyCompositionFlowTest {
    private static HttpServer model;
    private static final AtomicReference<JsonNode> modelRequest = new AtomicReference<>();
    private static final AtomicReference<Double> modelConfidence = new AtomicReference<>(0.72);
    private static final AtomicBoolean modelAvailable = new AtomicBoolean(true);
    private static final AtomicBoolean fullBody = new AtomicBoolean(true);
    private static final AtomicBoolean visionCapable = new AtomicBoolean(true);
    private static final byte[] JPEG = jpegFixture();

    private static byte[] jpegFixture() {
        var bytes = new ByteArrayOutputStream();
        try (var output = new MemoryCacheImageOutputStream(bytes)) {
            ImageIO.write(new BufferedImage(32, 48, BufferedImage.TYPE_INT_RGB), "JPEG", output);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        return bytes.toByteArray();
    }

    @LocalServerPort int port;
    @Autowired ObjectMapper json;
    @Autowired ProfileService profiles;

    @DynamicPropertySource
    static void configureModel(DynamicPropertyRegistry properties) throws IOException {
        model = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        model.createContext("/api/show", exchange -> {
            var input = new ObjectMapper().readTree(exchange.getRequestBody());
            if (input.size() != 1 || !"test-vision-model".equals(input.path("model").asString())) {
                exchange.sendResponseHeaders(400, -1);
                exchange.close();
                return;
            }
            String capabilities = visionCapable.get() ? "[\"completion\",\"vision\"]" : "[\"completion\"]";
            byte[] body = ("{\"capabilities\":" + capabilities + "}").getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, body.length);
            try (var out = exchange.getResponseBody()) { out.write(body); }
        });
        model.createContext("/api/generate", exchange -> {
            modelRequest.set(new ObjectMapper().readTree(exchange.getRequestBody()));
            if (!modelAvailable.get()) {
                byte[] missing = "vision model unavailable".getBytes(StandardCharsets.UTF_8);
                exchange.sendResponseHeaders(404, missing.length);
                try (var out = exchange.getResponseBody()) { out.write(missing); }
                return;
            }
            String estimate = "{\"usable\":" + fullBody.get() + ",\"bodyFatPercentage\":21.5,\"confidence\":"
                    + modelConfidence.get() + "}";
            byte[] body = new ObjectMapper().writeValueAsBytes(Map.of("response", estimate));
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, body.length);
            try (var out = exchange.getResponseBody()) { out.write(body); }
        });
        model.start();
        properties.add("app.ollama-base-url", () -> "http://127.0.0.1:" + model.getAddress().getPort());
        properties.add("app.ollama-vision-model", () -> "test-vision-model");
    }

    @AfterAll static void stopModel() { if (model != null) model.stop(0); }

    @Test
    void estimatesOnlyForAuthenticatedProfileAndSendsImageOnlyToVisionModel() throws Exception {
        String owner = account("camera@example.test");
        String stranger = account("no-profile@example.test");
        assertEquals(401, imageRequest("invalid", JPEG).statusCode());
        assertEquals(404, imageRequest(stranger, JPEG).statusCode());
        assertEquals(400, imageRequest(owner, new byte[]{1, 2, 3, 4}).statusCode());
        assertEquals(400, imageRequest(owner, new byte[]{(byte) 0xff, (byte) 0xd8, 1, 2, (byte) 0xff, (byte) 0xd9}).statusCode());
        assertEquals(415, imageRequest(owner, JPEG, "image/png").statusCode());

        String profile = """
                {"age":42,"sex":"F","heightCm":165,"weightKg":76.5,"activity":"MODERATE","goal":"LOSE",
                 "daysPerWeek":3,"minutesPerSession":30,"equipment":"BODYWEIGHT","diet":"NONE","limitations":"dureri de genunchi"}
                """;
        assertEquals(200, request("PUT", "/profile", owner, profile, "application/json").statusCode());
        HttpResponse<byte[]> response = imageRequest(owner, JPEG);
        assertEquals(200, response.statusCode(), new String(response.body(), StandardCharsets.UTF_8));
        assertEquals("no-store", response.headers().firstValue("Cache-Control").orElse(""));
        JsonNode result = json.readTree(response.body());
        assertEquals(21.5, result.path("bodyFatPercentage").asDouble());
        assertEquals("Fit", result.path("category").asString());
        assertEquals(0.72, result.path("confidence").asDouble());
        assertEquals("OLLAMA_VISION_ESTIMATE", result.path("method").asString());
        assertTrue(result.path("limitations").size() >= 3);

        JsonNode sent = modelRequest.get();
        assertEquals("test-vision-model", sent.path("model").asString());
        assertEquals(Base64.getEncoder().encodeToString(JPEG), sent.path("images").get(0).asString());
        assertTrue(sent.path("prompt").asString().contains("vârsta=42"));
        assertTrue(sent.path("prompt").asString().contains("greutate_kg=76.5"));

        modelConfidence.set(0.1);
        try {
            assertEquals(422, imageRequest(owner, JPEG).statusCode());
        } finally {
            modelConfidence.set(0.72);
        }

        fullBody.set(false);
        try {
            assertEquals(422, imageRequest(owner, JPEG).statusCode());
        } finally {
            fullBody.set(true);
        }
        visionCapable.set(false);
        modelRequest.set(null);
        try {
            assertEquals(503, imageRequest(owner, JPEG).statusCode());
            assertNull(modelRequest.get(), "A model without vision must never receive the photo");
        } finally {
            visionCapable.set(true);
        }

        BodyCompositionServiceImpl disabled = new BodyCompositionServiceImpl(profiles, json,
                "http://127.0.0.1:1", "");
        ResponseStatusException disabledError = assertThrows(ResponseStatusException.class,
                () -> disabled.estimate("camera@example.test", JPEG));
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, disabledError.getStatusCode());

        modelAvailable.set(false);
        try {
            assertEquals(503, imageRequest(owner, JPEG).statusCode());
        } finally {
            modelAvailable.set(true);
        }
    }

    @Test
    void rejectsImagesOverFiveMegabytes() throws Exception {
        String owner = account("large-image@example.test");
        byte[] oversized = new byte[5 * 1024 * 1024 + 1];
        assertEquals(413, imageRequest(owner, oversized).statusCode());
    }

    private String account(String email) throws Exception {
        String body = json.writeValueAsString(Map.of("email", email, "displayName", "Camera test",
                "password", "test-password-123"));
        JsonNode result = json.readTree(request("POST", "/auth/register", null, body, "application/json").body());
        return result.path("accessToken").asString();
    }

    private HttpResponse<byte[]> imageRequest(String token, byte[] image) throws Exception {
        return imageRequest(token, image, "image/jpeg");
    }

    private HttpResponse<byte[]> imageRequest(String token, byte[] image, String contentType) throws Exception {
        var builder = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/api/body-composition/estimate"))
                .timeout(Duration.ofSeconds(30)).header("Content-Type", contentType).header("Accept", "application/json");
        if (token != null) builder.header("Authorization", "Bearer " + token);
        return HttpClient.newHttpClient().send(builder.POST(HttpRequest.BodyPublishers.ofByteArray(image)).build(),
                HttpResponse.BodyHandlers.ofByteArray());
    }

    private HttpResponse<byte[]> request(String method, String path, String token, String payload, String contentType)
            throws Exception {
        var builder = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/api" + path))
                .timeout(Duration.ofSeconds(30)).header("Accept", "application/json");
        if (token != null) builder.header("Authorization", "Bearer " + token);
        if (payload != null) builder.header("Content-Type", contentType);
        var publisher = payload == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(payload);
        return HttpClient.newHttpClient().send(builder.method(method, publisher).build(), HttpResponse.BodyHandlers.ofByteArray());
    }
}

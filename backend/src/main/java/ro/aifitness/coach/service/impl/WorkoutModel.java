package ro.aifitness.coach.service.impl;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.*;

@Component
class WorkoutModel {
    private final RestClient client;
    private final ObjectMapper json;
    private final String model;

    WorkoutModel(@Value("${app.ollama-base-url}") String url, @Value("${app.ollama-model}") String model,
                 ObjectMapper json) {
        var factory = new JdkClientHttpRequestFactory(HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build());
        factory.setReadTimeout(Duration.ofSeconds(40));
        this.client = RestClient.builder().baseUrl(url).requestFactory(factory).build();
        this.json = json;
        this.model = model;
    }

    JsonNode ask(String instruction, Object data) {
        try {
            var response = client.post().uri("/api/generate").body(Map.of("model",model,"stream",false,
                    "format","json","options",Map.of("temperature",0,"num_predict",1400),
                    "prompt", instruction + "\nDate de intrare JSON:\n" + json.writeValueAsString(data)))
                    .retrieve().body(JsonNode.class);
            if (response != null && response.path("response").isString()) {
                var result = json.readTree(response.get("response").asString());
                if (result != null && result.isObject()) return result;
            }
        } catch (org.springframework.web.client.RestClientException | tools.jackson.core.JacksonException ignored) {
            // Generation can continue from the same constrained catalog without Ollama.
        }
        return json.createObjectNode();
    }
}

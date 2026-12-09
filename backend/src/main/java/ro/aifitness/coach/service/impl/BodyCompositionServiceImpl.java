package ro.aifitness.coach.service.impl;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import ro.aifitness.coach.dto.BodyCompositionEstimateDto;
import ro.aifitness.coach.dto.ProfileDto;
import ro.aifitness.coach.service.BodyCompositionService;
import ro.aifitness.coach.service.ProfileService;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Service
public class BodyCompositionServiceImpl implements BodyCompositionService {
    private static final List<String> LIMITATIONS = List.of(
            "Estimarea este orientativă și nu înlocuiește evaluarea unui specialist sau măsurătorile validate.",
            "Categoria folosește praguri orientative pentru adulți și sexul din profil; nu ține cont de toate diferențele individuale sau de vârstă.",
            "Precizia depinde de încadrarea întregului corp, lumină, haine, postură și unghiul fotografiei.",
            "Imaginea este procesată temporar și nu este salvată de aplicație; este trimisă instanței Ollama configurate."
    );

    private final ProfileService profiles;
    private final RestClient ollama;
    private final ObjectMapper json;
    private final String visionModel;

    public BodyCompositionServiceImpl(ProfileService profiles, ObjectMapper json,
            @Value("${app.ollama-base-url}") String ollamaUrl,
            @Value("${app.ollama-vision-model:}") String visionModel) {
        this.profiles = profiles;
        this.json = json;
        this.visionModel = visionModel == null ? "" : visionModel.trim();
        var factory = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build());
        factory.setReadTimeout(Duration.ofSeconds(90));
        this.ollama = RestClient.builder().baseUrl(ollamaUrl).requestFactory(factory).build();
    }

    @Override
    public BodyCompositionEstimateDto estimate(String userEmail, byte[] jpeg) {
        ProfileDto profile = profiles.find(userEmail)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Completează profilul înainte de estimare."));
        if (visionModel.isBlank()) {
            throw unavailable("Estimarea fotografiei este dezactivată. Configurează un model Ollama vizual.");
        }

        String prompt = "Estimează prudent procentul de grăsime corporală vizibil în fotografie. "
                + "Este o estimare aproximativă, nu un diagnostic. Nu folosi IMC-ul ca procent de grăsime. "
                + "Dacă persoana nu este încadrată complet ori fotografia nu permite o estimare responsabilă, "
                + "returnează usable=false și un motiv scurt. Altfel returnează usable=true, "
                + "bodyFatPercentage (procent, 2–70) și confidence (0–1). "
                + "Contextul profilului: vârsta=" + profile.age() + ", sex=" + profile.sex()
                + ", înălțime_cm=" + profile.heightCm() + ", greutate_kg=" + profile.weightKg() + ".";

        try {
            JsonNode info = ollama.post().uri("/api/show")
                    .body(Map.of("model", visionModel)).retrieve().body(JsonNode.class);
            if (info == null || !info.path("capabilities").isArray()
                    || info.path("capabilities").valueStream().noneMatch(value -> "vision".equals(value.asString("")))) {
                throw unavailable("Modelul Ollama configurat nu confirmă suportul pentru imagini.");
            }
            JsonNode response = ollama.post().uri("/api/generate")
                    .body(Map.of("model", visionModel, "prompt", prompt, "stream", false,
                            "format", "json", "images", List.of(jpeg),
                            "options", Map.of("temperature", 0, "num_predict", 100)))
                    .retrieve().body(JsonNode.class);
            JsonNode result = response == null || !response.path("response").isString()
                    ? null : json.readTree(response.path("response").asString());
            if (result == null || !result.path("usable").isBoolean()) {
                throw unavailable("Modelul vizual nu a returnat o estimare validă.");
            }
            if (!result.path("usable").asBoolean()) {
                throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,
                        "Fotografia nu permite o estimare. Încearcă din nou cu întregul corp în cadru.");
            }
            if (!result.path("bodyFatPercentage").isNumber()
                    || !result.path("confidence").isNumber()) {
                throw unavailable("Modelul vizual nu a returnat o estimare validă.");
            }
            double percentage = result.path("bodyFatPercentage").asDouble();
            double confidence = result.path("confidence").asDouble();
            if (!Double.isFinite(percentage) || percentage < 2 || percentage > 70
                    || !Double.isFinite(confidence) || confidence < 0 || confidence > 1) {
                throw unavailable("Modelul vizual a returnat valori în afara intervalului acceptat.");
            }
            if (confidence < 0.25) {
                throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,
                        "Imaginea nu permite o estimare suficient de sigură. Îmbunătățește lumina și încadrează corpul complet.");
            }
            return new BodyCompositionEstimateDto(percentage, category(profile.sex(), percentage), confidence,
                    "OLLAMA_VISION_ESTIMATE", LIMITATIONS);
        } catch (RestClientException | JacksonException e) {
            throw unavailable("Serviciul local de analiză vizuală nu este disponibil sau nu a putut procesa fotografia.", e);
        }
    }

    private String category(String sex, double percentage) {
        if ("F".equals(sex)) {
            if (percentage < 14) return "Foarte redus";
            if (percentage < 21) return "Atletic";
            if (percentage < 25) return "Fit";
            if (percentage < 32) return "Mediu";
            return "Ridicat";
        }
        if (percentage < 6) return "Foarte redus";
        if (percentage < 14) return "Atletic";
        if (percentage < 18) return "Fit";
        if (percentage < 25) return "Mediu";
        return "Ridicat";
    }

    private ResponseStatusException unavailable(String message) {
        return new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, message);
    }

    private ResponseStatusException unavailable(String message, Exception cause) {
        return new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, message, cause);
    }
}

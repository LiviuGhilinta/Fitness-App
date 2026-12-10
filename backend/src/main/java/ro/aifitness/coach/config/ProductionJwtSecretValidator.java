package ro.aifitness.coach.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Component
@Profile("prod")
public class ProductionJwtSecretValidator {
    private static final String DEVELOPMENT_SECRET = "dev-only-change-this-secret-before-deployment-32bytes";

    public ProductionJwtSecretValidator(@Value("${app.security.jwt-secret:}") String secret) {
        if (secret == null || secret.isBlank() || DEVELOPMENT_SECRET.equals(secret)) {
            throw new IllegalStateException("Profilul prod necesită JWT_SECRET configurat cu un secret propriu de minimum 32 bytes.");
        }
        if (secret.getBytes(java.nio.charset.StandardCharsets.UTF_8).length < 32) {
            throw new IllegalStateException("JWT_SECRET din profilul prod trebuie să aibă minimum 32 bytes.");
        }
    }
}

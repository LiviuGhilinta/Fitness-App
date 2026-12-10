package ro.aifitness.coach.service;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import ro.aifitness.coach.dto.AuthResponse;

@Service
public class OAuthCodeExchangeService {
    private record PendingToken(AuthResponse response, Instant expiresAt) {}

    private final ConcurrentHashMap<String, PendingToken> pending = new ConcurrentHashMap<>();
    private final SecureRandom random = new SecureRandom();
    private final Clock clock;
    private final Duration lifetime;

    @Autowired
    public OAuthCodeExchangeService() {
        this(Clock.systemUTC(), Duration.ofSeconds(60));
    }

    OAuthCodeExchangeService(Clock clock, Duration lifetime) {
        this.clock = clock;
        this.lifetime = lifetime;
    }

    public String issue(AuthResponse auth) {
        pending.entrySet().removeIf(entry -> !clock.instant().isBefore(entry.getValue().expiresAt()));
        byte[] bytes = new byte[32];
        String code;
        do {
            random.nextBytes(bytes);
            code = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        } while (pending.containsKey(code));
        pending.put(code, new PendingToken(auth, clock.instant().plus(lifetime)));
        return code;
    }

    public AuthResponse exchange(String code) {
        PendingToken token = pending.remove(code);
        if (token == null || !clock.instant().isBefore(token.expiresAt())) {
            throw new IllegalArgumentException("Codul de autentificare a expirat sau a fost deja folosit. Reia autentificarea Google.");
        }
        return token.response();
    }
}

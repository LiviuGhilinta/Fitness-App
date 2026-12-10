package ro.aifitness.coach.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;
import ro.aifitness.coach.dto.AuthResponse;

class OAuthCodeExchangeServiceTest {
    @Test
    void codeCanBeExchangedOnlyOnce() {
        OAuthCodeExchangeService service = new OAuthCodeExchangeService(
                Clock.fixed(Instant.parse("2026-12-09T12:00:00Z"), ZoneOffset.UTC), Duration.ofSeconds(60));
        AuthResponse expected = new AuthResponse("jwt-token", "Bearer", "user@example.test", "User");

        String code = service.issue(expected);

        assertEquals(expected, service.exchange(code));
        assertThrows(IllegalArgumentException.class, () -> service.exchange(code));
    }

    @Test
    void expiredCodeCannotBeExchanged() {
        Clock clock = Clock.fixed(Instant.parse("2026-12-09T12:00:00Z"), ZoneOffset.UTC);
        OAuthCodeExchangeService service = new OAuthCodeExchangeService(clock, Duration.ofSeconds(-1));
        String code = service.issue(new AuthResponse("jwt-token", "Bearer", "user@example.test", "User"));

        assertThrows(IllegalArgumentException.class, () -> service.exchange(code));
    }
}

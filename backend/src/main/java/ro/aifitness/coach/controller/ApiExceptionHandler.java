package ro.aifitness.coach.controller;

import java.util.Map;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import ro.aifitness.coach.service.NutritionSafetyException;

@RestControllerAdvice
public class ApiExceptionHandler {
    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<?> badRequest(IllegalArgumentException exception) {
        return ResponseEntity.badRequest().body(Map.of("error", exception.getMessage()));
    }

    @ExceptionHandler(NutritionSafetyException.class)
    public ResponseEntity<?> nutritionBlocked(NutritionSafetyException exception) {
        return ResponseEntity.unprocessableEntity().body(Map.of(
                "code", "NUTRITION_PLAN_BLOCKED",
                "message", "Nu am generat planul pentru siguranța ta. Consultă un medic sau dietetician.",
                "blockingReasons", exception.reasons()));
    }

    @ExceptionHandler(BadCredentialsException.class)
    public ResponseEntity<?> unauthorized(BadCredentialsException exception) {
        return ResponseEntity.status(401).body(Map.of("error", "Email sau parolă incorectă."));
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<?> conflict(DataIntegrityViolationException exception) {
        return ResponseEntity.status(409).body(Map.of("error", "Înregistrarea există deja."));
    }

    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<?> unavailable(IllegalStateException exception) {
        return ResponseEntity.status(503).body(Map.of("error", exception.getMessage()));
    }
}

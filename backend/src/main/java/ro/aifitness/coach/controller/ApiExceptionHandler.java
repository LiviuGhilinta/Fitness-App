package ro.aifitness.coach.controller;
import org.springframework.http.*;import org.springframework.security.authentication.BadCredentialsException;import org.springframework.web.bind.annotation.*;import org.springframework.dao.DataIntegrityViolationException;import java.util.Map;
@RestControllerAdvice public class ApiExceptionHandler{
 @ExceptionHandler(IllegalArgumentException.class)public ResponseEntity<?> badRequest(IllegalArgumentException e){return ResponseEntity.badRequest().body(Map.of("error",e.getMessage()));}
 @ExceptionHandler(BadCredentialsException.class)public ResponseEntity<?> unauthorized(BadCredentialsException e){return ResponseEntity.status(401).body(Map.of("error","Email sau parolă incorectă."));}
 @ExceptionHandler(DataIntegrityViolationException.class)public ResponseEntity<?> conflict(DataIntegrityViolationException e){return ResponseEntity.status(409).body(Map.of("error","Înregistrarea există deja."));}
 @ExceptionHandler(IllegalStateException.class)public ResponseEntity<?> unavailable(IllegalStateException e){return ResponseEntity.status(503).body(Map.of("error",e.getMessage()));}
}
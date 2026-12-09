package ro.aifitness.coach.controller;

import jakarta.validation.Valid;
import java.util.Map;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import ro.aifitness.coach.dto.PlanResponseDto;
import ro.aifitness.coach.dto.ProfileDto;
import ro.aifitness.coach.service.FitnessPlanService;

@RestController
@RequestMapping("/api/plans")
public class PlanController {
    private final FitnessPlanService plans;

    public PlanController(FitnessPlanService plans) {
        this.plans = plans;
    }

    @PostMapping("/generate")
    public PlanResponseDto generate(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody ProfileDto profile) {
        return plans.generate(jwt.getSubject(), profile);
    }

    @GetMapping("/latest")
    public ResponseEntity<PlanResponseDto> latest(@AuthenticationPrincipal Jwt jwt) {
        return plans.latest(jwt.getSubject())
                .map(plan -> ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(plan))
                .orElseGet(() -> ResponseEntity.noContent().cacheControl(CacheControl.noStore()).build());
    }

    @GetMapping
    public Map<String,Object> history(@AuthenticationPrincipal Jwt jwt) {
        return Map.of("items", plans.history(jwt.getSubject()));
    }
}

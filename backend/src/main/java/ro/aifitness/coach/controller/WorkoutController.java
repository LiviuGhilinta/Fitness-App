package ro.aifitness.coach.controller;

import org.springframework.core.io.FileSystemResource;
import org.springframework.http.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import ro.aifitness.coach.dto.WorkoutPlanDto;
import ro.aifitness.coach.service.WorkoutService;

@RestController
@RequestMapping("/api/workouts")
public class WorkoutController {
    private final WorkoutService workouts;
    public WorkoutController(WorkoutService workouts) { this.workouts = workouts; }

    @PostMapping("/generate")
    public WorkoutPlanDto generate(@AuthenticationPrincipal Jwt jwt) {
        return workouts.generate(jwt.getSubject());
    }

    @GetMapping("/latest")
    public ResponseEntity<WorkoutPlanDto> latest(@AuthenticationPrincipal Jwt jwt) {
        return workouts.latest(jwt.getSubject())
                .map(plan -> ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(plan))
                .orElseGet(() -> ResponseEntity.noContent().cacheControl(CacheControl.noStore()).build());
    }

    @GetMapping("/media/{id}/{kind}")
    public ResponseEntity<FileSystemResource> media(@PathVariable String id, @PathVariable String kind) {
        return workouts.media(id, kind).map(path -> ResponseEntity.ok()
                .contentType(kind.equals("image") ? MediaType.IMAGE_JPEG : MediaType.IMAGE_GIF)
                .body(new FileSystemResource(path))).orElseGet(() -> ResponseEntity.notFound().build());
    }
}

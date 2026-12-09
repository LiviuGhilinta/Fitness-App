package ro.aifitness.coach.controller;
import ro.aifitness.coach.dto.*;
import ro.aifitness.coach.service.PlanJobService;
import jakarta.validation.Valid;
import org.springframework.http.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
@RestController @RequestMapping("/api/plans/jobs")
public class PlanJobController {
 private final PlanJobService jobs;
 public PlanJobController(PlanJobService jobs){this.jobs=jobs;}
 @PostMapping public ResponseEntity<PlanJobResponseDto> start(@AuthenticationPrincipal Jwt jwt,@Valid @RequestBody PlanGenerationRequest request){
  return ResponseEntity.accepted().body(jobs.start(jwt.getSubject(),request));
 }
 @GetMapping("/{jobId}") public ResponseEntity<PlanJobResponseDto> poll(@AuthenticationPrincipal Jwt jwt,@PathVariable String jobId){
  PlanJobResponseDto job=jobs.poll(jwt.getSubject(),jobId);
  return job==null?ResponseEntity.notFound().build():ResponseEntity.ok(job);
 }
}

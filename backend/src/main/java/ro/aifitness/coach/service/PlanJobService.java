package ro.aifitness.coach.service;
import ro.aifitness.coach.dto.*;
public interface PlanJobService {
 PlanJobResponseDto start(String email,PlanGenerationRequest request);
 PlanJobResponseDto poll(String email,String jobId);
}

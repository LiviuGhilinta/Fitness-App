package ro.aifitness.coach.service;

import java.nio.file.Path;
import java.util.Optional;
import ro.aifitness.coach.dto.WorkoutPlanDto;

public interface WorkoutService {
    WorkoutPlanDto generate(String email);
    Optional<WorkoutPlanDto> latest(String email);
    Optional<Path> media(String id, String kind);
}

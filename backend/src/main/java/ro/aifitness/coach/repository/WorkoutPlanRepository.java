package ro.aifitness.coach.repository;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import ro.aifitness.coach.entity.WorkoutPlanEntity;

public interface WorkoutPlanRepository extends JpaRepository<WorkoutPlanEntity,String> {
    Optional<WorkoutPlanEntity> findFirstByUserEmailAndProfileHashOrderByCreatedAtDescIdDesc(String email, String profileHash);
}

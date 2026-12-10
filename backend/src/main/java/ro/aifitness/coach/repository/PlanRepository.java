package ro.aifitness.coach.repository;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import ro.aifitness.coach.dto.PlanHistoryDto;
import ro.aifitness.coach.entity.PlanEntity;

public interface PlanRepository extends JpaRepository<PlanEntity, String> {
    Optional<PlanEntity> findFirstByUserEmailAndStructuredPlanIsNotNullOrderByCreatedAtDescIdDesc(String userEmail);
    List<PlanHistoryDto> findTop10ByUserEmailOrderByCreatedAtDesc(String userEmail);
}

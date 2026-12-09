package ro.aifitness.coach.repository;
import ro.aifitness.coach.entity.FoodPreferenceSummaryEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
public interface FoodPreferenceSummaryRepository extends JpaRepository<FoodPreferenceSummaryEntity,String> {
 Optional<FoodPreferenceSummaryEntity> findByUserEmail(String userEmail);
}

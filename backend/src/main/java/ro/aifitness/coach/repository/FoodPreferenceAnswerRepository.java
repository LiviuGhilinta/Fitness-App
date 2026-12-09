package ro.aifitness.coach.repository;
import ro.aifitness.coach.entity.FoodPreferenceAnswerEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
public interface FoodPreferenceAnswerRepository extends JpaRepository<FoodPreferenceAnswerEntity,String> {
 List<FoodPreferenceAnswerEntity> findAllByUserEmailOrderByQuestionId(String userEmail);
 void deleteByUserEmail(String userEmail);
}

package ro.aifitness.coach.entity;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;
@Entity @Table(name="food_preference_summaries",uniqueConstraints=@UniqueConstraint(name="uk_food_pref_summary_email",columnNames="userEmail"))
public class FoodPreferenceSummaryEntity {
 @Id private String id=UUID.randomUUID().toString();
 @Column(nullable=false) private String userEmail;
 @Column(length=200) private String breakfastCategory;
 @Column(length=200) private String lunchCategory;
 @Column(length=200) private String dinnerCategory;
 @Column(nullable=false) private String source;
 @Column(nullable=false) private Instant updatedAt=Instant.now();
 protected FoodPreferenceSummaryEntity(){}
 public FoodPreferenceSummaryEntity(String email,String breakfast,String lunch,String dinner,String source){this.userEmail=email;this.breakfastCategory=breakfast;this.lunchCategory=lunch;this.dinnerCategory=dinner;this.source=source;this.updatedAt=Instant.now();}
 public String getUserEmail(){return userEmail;}public String getBreakfastCategory(){return breakfastCategory;}public String getLunchCategory(){return lunchCategory;}public String getDinnerCategory(){return dinnerCategory;}public String getSource(){return source;}public Instant getUpdatedAt(){return updatedAt;}
 public void update(String breakfast,String lunch,String dinner,String source){this.breakfastCategory=breakfast;this.lunchCategory=lunch;this.dinnerCategory=dinner;this.source=source;this.updatedAt=Instant.now();}
}

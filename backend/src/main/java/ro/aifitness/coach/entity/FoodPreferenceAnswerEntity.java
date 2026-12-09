package ro.aifitness.coach.entity;
import jakarta.persistence.*;
import java.util.UUID;
@Entity @Table(name="food_preference_answers",indexes=@Index(name="idx_food_pref_user",columnList="userEmail,questionId"))
public class FoodPreferenceAnswerEntity {
 @Id private String id=UUID.randomUUID().toString();
 @Column(nullable=false) private String userEmail;
 @Column(nullable=false) private String questionId;
 @Column(nullable=false) private String mealSlot;
 @Column(nullable=false) private String selectedFoodId;
 @Column(nullable=false,length=500) private String selectedFoodName;
 @Column(length=200) private String selectedCategory;
 @Column(nullable=false) private String alternativeFoodId;
 protected FoodPreferenceAnswerEntity(){}
 public FoodPreferenceAnswerEntity(String userEmail,String questionId,String mealSlot,String selectedFoodId,String selectedFoodName,String selectedCategory,String alternativeFoodId){this.userEmail=userEmail;this.questionId=questionId;this.mealSlot=mealSlot;this.selectedFoodId=selectedFoodId;this.selectedFoodName=selectedFoodName;this.selectedCategory=selectedCategory;this.alternativeFoodId=alternativeFoodId;}
 public String getUserEmail(){return userEmail;}public String getQuestionId(){return questionId;}public String getMealSlot(){return mealSlot;}public String getSelectedFoodId(){return selectedFoodId;}public String getSelectedFoodName(){return selectedFoodName;}public String getSelectedCategory(){return selectedCategory;}public String getAlternativeFoodId(){return alternativeFoodId;}
}

package ro.aifitness.coach.entity;
import jakarta.persistence.*;import java.time.Instant;import java.util.UUID;
@Entity @Table(name="fitness_plans",indexes=@Index(name="idx_plan_email_date",columnList="userEmail,createdAt"))
public class PlanEntity{
 @Id private String id=UUID.randomUUID().toString();@Column(nullable=false)private String userEmail;@Column(nullable=false,length=12000)private String planText;private double bmi;private int estimatedCalories;private String goal;@Column(nullable=false)private Instant createdAt=Instant.now();
 @Column(columnDefinition="TEXT") private String structuredPlan;
 public String getStructuredPlan(){return structuredPlan;}
 public void setStructuredPlan(String structuredPlan){this.structuredPlan=structuredPlan;}
 protected PlanEntity(){}public PlanEntity(String email,String text,double bmi,int calories,String goal){this.userEmail=email;this.planText=text;this.bmi=bmi;this.estimatedCalories=calories;this.goal=goal;}
 public String getId(){return id;}public String getPlanText(){return planText;}public double getBmi(){return bmi;}public int getEstimatedCalories(){return estimatedCalories;}public String getGoal(){return goal;}public Instant getCreatedAt(){return createdAt;}
}
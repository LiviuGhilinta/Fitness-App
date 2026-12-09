package ro.aifitness.coach.entity;
import jakarta.persistence.*;import java.util.UUID;
@Entity @Table(name="fitness_profiles",indexes=@Index(name="idx_profile_email",columnList="userEmail",unique=true))
public class ProfileEntity{
 @Id private String id=UUID.randomUUID().toString();@Column(nullable=false,unique=true) private String userEmail;
 private int age;private String sex;private double heightCm,weightKg;private String activity,goal,equipment,diet,limitations;private int daysPerWeek,minutesPerSession;
 protected ProfileEntity(){} public ProfileEntity(String email){userEmail=email;}
 public void update(int age,String sex,double height,double weight,String activity,String goal,int days,int minutes,String equipment,String diet,String limits){this.age=age;this.sex=sex;this.heightCm=height;this.weightKg=weight;this.activity=activity;this.goal=goal;this.daysPerWeek=days;this.minutesPerSession=minutes;this.equipment=equipment;this.diet=diet;this.limitations=limits;}
 public String getUserEmail(){return userEmail;}public int getAge(){return age;}public String getSex(){return sex;}public double getHeightCm(){return heightCm;}public double getWeightKg(){return weightKg;}public String getActivity(){return activity;}public String getGoal(){return goal;}public int getDaysPerWeek(){return daysPerWeek;}public int getMinutesPerSession(){return minutesPerSession;}public String getEquipment(){return equipment;}public String getDiet(){return diet;}public String getLimitations(){return limitations;}
}
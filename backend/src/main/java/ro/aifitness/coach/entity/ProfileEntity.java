package ro.aifitness.coach.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import java.util.UUID;

@Entity
@Table(name = "fitness_profiles", indexes = @Index(name = "idx_profile_email", columnList = "userEmail", unique = true))
public class ProfileEntity {
    @Id
    private String id = UUID.randomUUID().toString();
    @Column(nullable = false, unique = true)
    private String userEmail;

    private int age;
    private String sex;
    private double heightCm;
    private double weightKg;
    private String activity;
    private String goal;
    private String equipment;
    private String diet;
    private String limitations;
    private String allergies;
    private int daysPerWeek;
    private int minutesPerSession;

    @Column private Double targetWeightKg;
    @Column private Integer targetWeeks;
    @Column private Double bodyFatPercentage;
    @Column private Boolean pregnancyOrNursing = false;
    @Column private Boolean medicalCondition = false;
    @Column private Boolean eatingDisorderHistory = false;

    protected ProfileEntity() { }

    public ProfileEntity(String email) {
        userEmail = email;
    }

    public void update(int age, String sex, double height, double weight, String activity, String goal,
            int days, int minutes, String equipment, String diet, String limits, Double targetWeight,
            Integer targetWeeks, Double bodyFat, Boolean pregnancy, Boolean condition,
            Boolean eatingHistory, String allergies) {
        this.age = age;
        this.sex = sex;
        heightCm = height;
        weightKg = weight;
        this.activity = activity;
        this.goal = goal;
        daysPerWeek = days;
        minutesPerSession = minutes;
        this.equipment = equipment;
        this.diet = diet;
        limitations = limits;
        targetWeightKg = targetWeight;
        this.targetWeeks = targetWeeks;
        bodyFatPercentage = bodyFat;
        pregnancyOrNursing = pregnancy == null ? false : pregnancy;
        medicalCondition = condition == null ? false : condition;
        eatingDisorderHistory = eatingHistory == null ? false : eatingHistory;
        this.allergies = allergies;
    }

    public String getUserEmail() { return userEmail; }
    public int getAge() { return age; }
    public String getSex() { return sex; }
    public double getHeightCm() { return heightCm; }
    public double getWeightKg() { return weightKg; }
    public String getActivity() { return activity; }
    public String getGoal() { return goal; }
    public int getDaysPerWeek() { return daysPerWeek; }
    public int getMinutesPerSession() { return minutesPerSession; }
    public String getEquipment() { return equipment; }
    public String getDiet() { return diet; }
    public String getLimitations() { return limitations; }
    public Double getTargetWeightKg() { return targetWeightKg; }
    public Integer getTargetWeeks() { return targetWeeks; }
    public Double getBodyFatPercentage() { return bodyFatPercentage; }
    public Boolean getPregnancyOrNursing() { return pregnancyOrNursing; }
    public Boolean getMedicalCondition() { return medicalCondition; }
    public Boolean getEatingDisorderHistory() { return eatingDisorderHistory; }
    public String getAllergies() { return allergies; }
}

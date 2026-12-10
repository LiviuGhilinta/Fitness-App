package ro.aifitness.coach.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record ProfileDto(
        @Min(1) @Max(120) int age,
        @NotBlank @Pattern(regexp = "M|F") String sex,
        @DecimalMin("130") @DecimalMax("220") double heightCm,
        @DecimalMin("40") @DecimalMax("250") double weightKg,
        @NotBlank @Pattern(regexp = "SEDENTARY|MODERATE|ACTIVE") String activity,
        @NotBlank @Pattern(regexp = "LOSE|MUSCLE|MAINTAIN|ENDURANCE") String goal,
        @Min(2) @Max(7) int daysPerWeek,
        @Min(20) @Max(120) int minutesPerSession,
        @NotBlank @Pattern(regexp = "BODYWEIGHT|HOME_DUMBBELLS|GYM") String equipment,
        @NotBlank @Pattern(regexp = "NONE|VEGETARIAN|VEGAN|GLUTEN_FREE|DAIRY_FREE") String diet,
        String limitations,
        @DecimalMin("30") @DecimalMax("250") Double targetWeightKg,
        @Min(1) @Max(104) Integer targetWeeks,
        @DecimalMin("2") @DecimalMax("60") Double bodyFatPercentage,
        Boolean pregnancyOrNursing,
        Boolean medicalCondition,
        Boolean eatingDisorderHistory,
        String allergies) {

    public ProfileDto(int age, String sex, double heightCm, double weightKg, String activity, String goal,
            int daysPerWeek, int minutesPerSession, String equipment, String diet, String limitations) {
        this(age, sex, heightCm, weightKg, activity, goal, daysPerWeek, minutesPerSession, equipment, diet,
                limitations, null, null, null, false, false, false, null);
    }
}

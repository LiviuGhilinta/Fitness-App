package ro.aifitness.coach.dto;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
public record PlanGenerationRequest(
 @Min(18) @Max(80) int age,
 @NotBlank @Pattern(regexp="M|F") String sex,
 @DecimalMin("130") @DecimalMax("220") double heightCm,
 @DecimalMin("40") @DecimalMax("250") double weightKg,
 @NotBlank @Pattern(regexp="SEDENTARY|MODERATE|ACTIVE") String activity,
 @NotBlank @Pattern(regexp="LOSE|MUSCLE|MAINTAIN|ENDURANCE") String goal,
 @Min(2) @Max(7) int daysPerWeek,
 @Min(20) @Max(120) int minutesPerSession,
 @NotBlank @Pattern(regexp="BODYWEIGHT|HOME_DUMBBELLS|GYM") String equipment,
 @NotBlank @Pattern(regexp="NONE|VEGETARIAN|VEGAN|GLUTEN_FREE|DAIRY_FREE") String diet,
 String limitations,
 @Min(1) @Max(7) int periodDays
) {
 public ProfileDto profile(){return new ProfileDto(age,sex,heightCm,weightKg,activity,goal,daysPerWeek,minutesPerSession,equipment,diet,limitations);}
}

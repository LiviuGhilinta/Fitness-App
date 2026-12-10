package ro.aifitness.coach.dto;

public record NutritionTargetsDto(int calories, double proteinG, double fatG, double carbsG,
                                 double bmr, double tdee, String method) {}

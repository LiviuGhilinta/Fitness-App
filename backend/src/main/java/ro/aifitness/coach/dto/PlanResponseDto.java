package ro.aifitness.coach.dto;

import java.util.List;

public record PlanResponseDto(
        String id,
        double bmi,
        String bmiCategory,
        int estimatedCalories,
        String plan,
        String model,
        boolean generatedByOllama,
        List<FoodDto> foodContext,
        List<String> safetyNotes,
        int periodDays,
        List<MealDayDto> mealPlan,
        List<DailyTotalsDto> dailyTotals,
        NutritionTargetsDto nutritionTargets,
        List<PlanIssueDto> validationIssues,
        List<String> blockingReasons) {

    public PlanResponseDto(String id, double bmi, String bmiCategory, int estimatedCalories, String plan,
            String model, boolean generatedByOllama, List<FoodDto> foodContext, List<String> safetyNotes,
            int periodDays, List<MealDayDto> mealPlan, List<DailyTotalsDto> dailyTotals) {
        this(id, bmi, bmiCategory, estimatedCalories, plan, model, generatedByOllama, foodContext, safetyNotes,
                periodDays, mealPlan, dailyTotals, null, List.of(), List.of());
    }
}

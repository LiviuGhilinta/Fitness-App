package ro.aifitness.coach.dto;
import java.util.*;
public record PlanResponseDto(String id,double bmi,String bmiCategory,int estimatedCalories,String plan,String model,boolean generatedByOllama,List<FoodDto> foodContext,List<String> safetyNotes,int periodDays,List<MealDayDto> mealPlan,List<DailyTotalsDto> dailyTotals) {}

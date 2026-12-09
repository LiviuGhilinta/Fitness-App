package ro.aifitness.coach.dto;
import java.util.List;
public record MealDto(String slot,List<MealItemDto> items,NutrientsDto totals) {}

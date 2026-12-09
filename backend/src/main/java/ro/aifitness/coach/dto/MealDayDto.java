package ro.aifitness.coach.dto;
import java.time.LocalDate;
import java.util.List;
public record MealDayDto(int day,LocalDate date,List<MealDto> meals,NutrientsDto totals) {}

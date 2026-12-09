package ro.aifitness.coach.dto;import java.time.Instant;
public record PlanHistoryDto(String id,String goal,double bmi,int estimatedCalories,Instant createdAt) {}
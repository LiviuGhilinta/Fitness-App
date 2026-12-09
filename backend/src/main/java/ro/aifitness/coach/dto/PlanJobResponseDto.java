package ro.aifitness.coach.dto;
import java.time.Instant;
public record PlanJobResponseDto(String jobId,String status,int progressPercent,String stage,String message,Instant createdAt,Instant updatedAt,PlanResponseDto plan,String error) {}

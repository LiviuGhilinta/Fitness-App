package ro.aifitness.coach.dto;

import java.time.Instant;
import java.util.List;

public record WorkoutPlanDto(String id, Instant createdAt, String level, String bmiCategory, List<Week> weeks) {
    public record Week(int week, String style, List<Day> days) {}
    public record Day(int day, String title, boolean rest, List<Exercise> exercises) {}
    public record Exercise(String id, String name, String bodyPart, String equipment, String target,
                           String instructions, String instructionsRo, String imageUrl, String gifUrl, String attribution,
                           int sets, int reps, int restSeconds) {}
}

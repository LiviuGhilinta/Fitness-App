package ro.aifitness.coach.controller;

import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ro.aifitness.coach.repository.ExerciseCatalog;
import ro.aifitness.coach.repository.FoodRepository;

@RestController
@RequestMapping("/api")
public class HealthController {
    private final FoodRepository foods;
    private final ExerciseCatalog exercises;

    public HealthController(FoodRepository foods, ExerciseCatalog exercises) {
        this.foods = foods;
        this.exercises = exercises;
    }

    @GetMapping("/health")
    public Map<String, Object> health() {
        ExerciseCatalog.Health exerciseHealth = exercises.health();
        return Map.of("status", "ok", "foodsDatabase", foods.isAvailable(),
                "exerciseCatalog", Map.of("available", exerciseHealth.available(),
                        "exerciseCount", exerciseHealth.exerciseCount(), "message", exerciseHealth.message()));
    }
}

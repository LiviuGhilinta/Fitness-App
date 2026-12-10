package ro.aifitness.coach.service;

import java.util.List;

public class NutritionSafetyException extends RuntimeException {
    private final List<String> reasons;
    public NutritionSafetyException(List<String> reasons) {
        super(String.join(" ", reasons));
        this.reasons = List.copyOf(reasons);
    }
    public List<String> reasons() { return reasons; }
}

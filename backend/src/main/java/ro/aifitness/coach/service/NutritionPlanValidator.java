package ro.aifitness.coach.service;

import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;
import ro.aifitness.coach.dto.*;

/** Revalidates meal totals computed from database nutrition values before a plan is saved. */
@Service
public class NutritionPlanValidator {
    public List<PlanIssueDto> validate(List<MealDayDto> days, NutritionTargetsDto target) {
        List<PlanIssueDto> issues = new ArrayList<>();
        for (MealDayDto day : days) {
            double calorieDeviation = Math.abs(day.totals().kcal() - target.calories()) / target.calories();
            double proteinDeviation = Math.abs(day.totals().proteinG() - target.proteinG()) / target.proteinG();
            if (day.meals().size() < 3) issues.add(new PlanIssueDto("MEAL_COUNT", "BLOCK", "Ziua " + day.day() + " trebuie să conțină cel puțin trei mese."));
            if (calorieDeviation > .25) issues.add(new PlanIssueDto("CALORIE_TARGET_BLOCK", "BLOCK", "Ziua " + day.day() + " se abate cu peste 25% de la ținta energetică."));
            else if (calorieDeviation > .07) issues.add(new PlanIssueDto("CALORIE_TARGET_DEVIATION", "WARNING", "Ziua " + day.day() + ": totalul energetic se abate cu peste 7% de la țintă."));
            if (proteinDeviation > .10) issues.add(new PlanIssueDto("PROTEIN_TARGET_DEVIATION", "WARNING", "Ziua " + day.day() + ": proteinele se abat cu peste 10% de la țintă."));
            for (MealDto meal : day.meals()) for (MealItemDto item : meal.items()) {
                double min = "SNACK".equals(meal.slot()) ? 50 : 150;
                double max = "SNACK".equals(meal.slot()) ? 350 : 750;
                if (item.grams() < min || item.grams() > max)
                    issues.add(new PlanIssueDto("PORTION_OUT_OF_RANGE", "BLOCK", "Porția pentru " + item.name() + " depășește intervalul practic pentru această masă."));
            }
        }
        return List.copyOf(issues);
    }
}

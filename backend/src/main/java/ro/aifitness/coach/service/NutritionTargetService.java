package ro.aifitness.coach.service;

import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;
import ro.aifitness.coach.dto.NutritionTargetsDto;
import ro.aifitness.coach.dto.ProfileDto;

/** Pure calculator: all nutritional arithmetic remains in application code, never in the LLM. */
@Service
public class NutritionTargetService {
    // Activity factors retain the project values. Mifflin-St Jeor: https://doi.org/10.1093/ajcn/51.2.241
    // Katch-McArdle is only used when a user-supplied body-fat value is available; photo classification is never fed here.
    public NutritionTargetsDto calculate(ProfileDto p) {
        double bmi = p.weightKg() / Math.pow(p.heightCm() / 100.0, 2);
        Double fatPct = p.bodyFatPercentage();
        boolean measuredFat = fatPct != null && fatPct >= 2 && fatPct <= 60;
        double bmr = measuredFat
                ? 370 + 21.6 * p.weightKg() * (1 - fatPct / 100.0)
                : 10 * p.weightKg() + 6.25 * p.heightCm() - 5 * p.age() + (p.sex().equals("M") ? 5 : -161);
        double factor = switch (p.activity()) { case "ACTIVE" -> 1.7; case "SEDENTARY" -> 1.2; default -> 1.5; };
        double tdee = bmr * factor;
        double dailyDelta = 0;
        if (p.goal().equals("LOSE")) dailyDelta = -250;
        if (p.goal().equals("MUSCLE")) dailyDelta = 200;
        if (p.targetWeightKg() != null && p.targetWeeks() != null && p.targetWeeks() > 0) {
            double changeKg = p.targetWeightKg() - p.weightKg();
            double weeklyRate = changeKg / p.targetWeeks();
            // Conservative caps: <=1% body mass and <=1 kg/week (project guardrail informed by CDC gradual-loss guidance:
            // https://www.cdc.gov/healthy-weight-growth/losing-weight/); gain cap 0.25%/week is a project assumption.
            if (weeklyRate < 0) weeklyRate = Math.max(weeklyRate, -Math.min(p.weightKg() * .01, 1.0));
            else weeklyRate = Math.min(weeklyRate, p.weightKg() * .0025);
            dailyDelta = weeklyRate * 7700 / 7.0; // Rough 7,700 kcal/kg heuristic; NIDDK warns dynamic response differs: https://www.niddk.nih.gov/health-information/professionals/diabetes-discoveries-practice/nih-body-weight-planner
        }
        // Project guardrail (not a personalized prescription): max(BMR, 1,500 M / 1,200 F).
        // CDC educational material advises not going below 1,200 kcal/day: https://stacks.cdc.gov/view/cdc/146514
        double minCalories = Math.max(bmr, p.sex().equals("M") ? 1500 : 1200);
        int calories = (int) Math.round(Math.max(minCalories, tdee + dailyDelta));
        double proteinBasis = bmi >= 30 && measuredFat ? p.weightKg() * (1 - fatPct / 100.0) : p.weightKg();
        // Use 2.0 g/kg within the user-requested 1.6–2.2 band; ISSN reports 1.4–2.0 g/kg for most exercising adults:
        // https://pubmed.ncbi.nlm.nih.gov/28642676/
        double protein = Math.min(proteinBasis * 2.0, proteinBasis * 2.2);
        // Minimum 0.6 g/kg and 20% energy fat are project guardrails; macro calories use 4/4/9 kcal per gram.
        double fat = Math.max(p.weightKg() * .6, calories * .20 / 9.0);
        if (protein * 4 + fat * 9 > calories) {
            fat = Math.max(0, (calories - protein * 4) / 9.0);
        }
        double carbs = Math.max(0, (calories - protein * 4 - fat * 9) / 4.0);
        return new NutritionTargetsDto(calories, round(protein), round(fat), round(carbs), round(bmr), round(tdee), measuredFat ? "Katch-McArdle" : "Mifflin-St Jeor");
    }

    public List<String> blockingReasons(ProfileDto p) {
        List<String> reasons = new ArrayList<>();
        if ((p.targetWeightKg() == null) != (p.targetWeeks() == null)) reasons.add("Completează atât greutatea-țintă, cât și termenul, sau lasă-le pe ambele necompletate.");
        if (p.age() < 18 || p.age() > 80) reasons.add("Planurile alimentare sunt disponibile doar pentru adulți între 18 și 80 de ani.");
        if ("M".equals(p.sex()) && Boolean.TRUE.equals(p.pregnancyOrNursing())) reasons.add("Opțiunea sarcină sau alăptare nu este disponibilă pentru profilul masculin.");
        if (Boolean.TRUE.equals(p.pregnancyOrNursing())) reasons.add("Sarcina sau alăptarea necesită recomandări individuale de la medic/dietetician.");
        if (Boolean.TRUE.equals(p.medicalCondition())) reasons.add("Ai declarat o afecțiune medicală; discută țintele cu medicul înainte de un plan alimentar.");
        if (Boolean.TRUE.equals(p.eatingDisorderHistory())) reasons.add("Pentru siguranță, istoricul tulburărilor alimentare necesită sprijin specializat.");
        String limits = p.limitations() == null ? "" : p.limitations().toLowerCase(java.util.Locale.ROOT);
        if ("VEGAN".equals(p.diet()) && (limits.contains("solicită carne") || limits.contains("requests chicken") || limits.contains("animal protein")))
            reasons.add("Preferința vegană intră în conflict cu cererea de alimente de origine animală; clarifică profilul înainte de generare.");
        if (p.targetWeightKg() != null && p.targetWeightKg() / Math.pow(p.heightCm() / 100.0, 2) < 18.5) reasons.add("Greutatea-țintă ar coborî IMC sub 18,5.");
        if (p.targetWeightKg() != null && p.targetWeeks() != null && p.targetWeeks() > 0) {
            double rate = Math.abs(p.targetWeightKg() - p.weightKg()) / p.targetWeeks();
            double weeklyLimit = p.targetWeightKg() < p.weightKg() ? Math.min(p.weightKg() * .01, 1.0) : p.weightKg() * .0025;
            if (rate > weeklyLimit + 1e-9) reasons.add("Ritmul ales depășește limita prudentă de schimbare a greutății.");
            if (("LOSE".equals(p.goal()) && p.targetWeightKg() >= p.weightKg())
                    || ("MUSCLE".equals(p.goal()) && p.targetWeightKg() <= p.weightKg()))
                reasons.add("Greutatea-țintă este în direcția opusă obiectivului selectat.");
        }
        return List.copyOf(reasons);
    }

    private static double round(double value) { return Math.round(value * 10) / 10.0; }
}

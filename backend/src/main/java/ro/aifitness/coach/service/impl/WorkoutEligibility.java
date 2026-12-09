package ro.aifitness.coach.service.impl;

import java.text.Normalizer;
import java.util.*;
import java.util.regex.Pattern;
import ro.aifitness.coach.dto.ProfileDto;
import ro.aifitness.coach.repository.ExerciseCatalog.Entry;

final class WorkoutEligibility {
    // Narrow, reviewed subsets. Do not infer joint loading from the primary muscle alone.
    private static final Set<String> KNEE = Set.of("1769","1428","0659","0577","1678","0396","0387","0602");
    private static final Set<String> BACK = Set.of("1769","1428","1373","0577","1678","0396");
    private static final Set<String> SHOULDER = Set.of("1373","3013","3667","1379");
    // The local catalog has no impact/load field. Keep the profile rules tied to
    // reviewed movement IDs instead of inferring impact from muscle group.
    private static final Set<String> HIGH_KNEE_LOAD = Set.of("0739","1760","2368");
    private static final Pattern KNEE_TEXT = part("genunchi(?:i|ul|ului)?|knee(?:s)?");
    private static final Pattern BACK_TEXT = part("spate|zona lombara|lombara?|(?:lower |low )?back");
    private static final Pattern SHOULDER_TEXT = part("umar(?:ul|ului)?|umeri|shoulder(?:s)?");

    private WorkoutEligibility() {}

    private static Pattern part(String body) {
        String context = "(?:am|cu|la|de|in|un|o|the|of|my|probleme|problema|disconfort|dureri|durere|"
                + "limitare|limitari|sensibil|sensibili|sensibilitate|drept|stang|stanga|dreapta|pain|discomfort|"
                + "issue|issues|problem|problems|limitation|limitations|mild|left|right)";
        return Pattern.compile("(?:" + context + " )*(?:" + body + ")(?: " + context + ")*");
    }

    static List<Entry> candidates(ProfileDto p, Collection<Entry> entries) {
        double bmi = ro.aifitness.coach.service.BodyMassIndex.calculate(p.weightKg(), p.heightCm());
        String text = Normalizer.normalize(Objects.toString(p.limitations(), ""), Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "").toLowerCase(Locale.ROOT).replace('-', ' ').trim();
        List<Set<String>> allowed = new ArrayList<>();
        for (String phrase : text.split("\\s*(?:[,;.+]|\\bsi\\b|\\band\\b)\\s*")) {
            String s = phrase.trim().replaceAll("\\s+", " ");
            if (Set.of("","none","nu","fara","fara restrictii","fara limitari","nu am","nu am limitari",
                    "low impact","impact redus","fara sarituri").contains(s)) continue;
            if (KNEE_TEXT.matcher(s).matches()) allowed.add(KNEE);
            else if (BACK_TEXT.matcher(s).matches()) allowed.add(BACK);
            else if (SHOULDER_TEXT.matcher(s).matches()) allowed.add(SHOULDER);
            else throw new IllegalArgumentException("Planul automat nu poate acoperi toate limitările din profil. "
                    + "Solicită îndrumare individuală pentru alegerea exercițiilor.");
        }
        return entries.stream().filter(e -> switch (p.equipment()) {
                    case "GYM" -> true;
                    case "HOME_DUMBBELLS" -> Set.of("body weight","dumbbell").contains(e.equipment());
                    default -> e.equipment().equals("body weight");
                })
                .filter(e -> bmi < 25 || !HIGH_KNEE_LOAD.contains(e.id()))
                .filter(e -> allowed.stream().allMatch(ids -> ids.contains(e.id())))
                .toList();
    }
}

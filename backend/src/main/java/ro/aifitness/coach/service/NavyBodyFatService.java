package ro.aifitness.coach.service;

import java.util.List;
import org.springframework.stereotype.Service;
import ro.aifitness.coach.dto.BodyCompositionEstimateDto;
import ro.aifitness.coach.dto.NavyMeasurementRequest;
import ro.aifitness.coach.dto.ProfileDto;

@Service
public class NavyBodyFatService {
    private static final List<String> NOTES = List.of("Formula US Navy este o estimare orientativă, nu un diagnostic.", "Măsoară de două ori în aceleași condiții; o măsurare incorectă schimbă rezultatul.", "Clasificarea folosește intervalul ACE orientativ pentru adulți.", "Acest rezultat nu este sfat medical.");

    public BodyCompositionEstimateDto estimate(ProfileDto profile, NavyMeasurementRequest input) {
        double height = profile.heightCm();
        if (height < 130 || height > 220 || input.waistCm() <= input.neckCm()) throw new IllegalArgumentException("Verifică măsurătorile: talia trebuie să fie mai mare decât gâtul.");
        double pct;
        if ("M".equals(profile.sex())) {
            pct = 495 / (1.0324 - .19077 * log10(input.waistCm() - input.neckCm()) + .15456 * log10(height)) - 450;
        } else {
            if (input.hipCm() == null || input.hipCm() < 50 || input.hipCm() > 180 || input.waistCm() + input.hipCm() <= input.neckCm())
                throw new IllegalArgumentException("Pentru formula Navy feminină, introdu și verifică măsura șoldurilor.");
            pct = 495 / (1.29579 - .35004 * log10(input.waistCm() + input.hipCm() - input.neckCm()) + .22100 * log10(height)) - 450;
        }
        if (!Double.isFinite(pct)) throw new IllegalArgumentException("Măsurătorile nu au produs un rezultat valid.");
        double midpoint = Math.max(2, Math.min(60, pct));
        double low = Math.max(2, midpoint - 3), high = Math.min(60, midpoint + 3);
        List<String> classes = categories(profile.sex(), low, high);
        return new BodyCompositionEstimateDto(null, String.join(" / ", classes), .65, "US_NAVY_TAPE_CLASSIFICATION", NOTES, classes,
                "orientativă", low, high);
    }

    private double log10(double value) { if (value <= 0) throw new IllegalArgumentException("Măsurătorile trebuie să fie pozitive."); return Math.log10(value); }
    private List<String> categories(String sex, double low, double high) {
        // ACE adult category thresholds: https://www.acefitness.org/about-ace/press-room/in-the-news/8602/body-fat-percentage-charting-averages-in-men-and-women-very-well-health/
        double[] limits = "F".equals(sex) ? new double[]{14,21,25,32} : new double[]{6,14,18,25};
        String[] names={"Sub nivel esențial","Atletic","Fitness","Mediu","Ridicat"};
        java.util.ArrayList<String> result=new java.util.ArrayList<>();double from=2;
        for(int i=0;i<names.length;i++){double to=i<limits.length?limits[i]:60;if(low<to&&high>=from)result.add(names[i]);from=to;}
        return List.copyOf(result);
    }
}

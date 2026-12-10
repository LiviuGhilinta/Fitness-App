package ro.aifitness.coach;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;
import ro.aifitness.coach.dto.NavyMeasurementRequest;
import ro.aifitness.coach.dto.ProfileDto;
import ro.aifitness.coach.service.NavyBodyFatService;

class NavyBodyFatServiceTest {
    private final NavyBodyFatService service = new NavyBodyFatService();

    @Test void maleFormulaReturnsRangeAndAceCategories() {
        var result=service.estimate(profile("M",180),new NavyMeasurementRequest(85,38,null));
        // Independent formula evaluation: 495/(1.0324-.19077*log10(47)+.15456*log10(180))-450 = 16.1066.
        assertNull(result.bodyFatPercentage());
        assertEquals(13.1,result.lowPct(),.1);
        assertEquals(19.1,result.highPct(),.1);
        assertTrue(result.category().contains("Atletic"));
        assertTrue(result.category().contains("Fitness"));
        assertTrue(result.category().contains("Mediu"));
    }

    @Test void femaleRequiresHipMeasurementAndBadRatiosAreRejected() {
        assertThrows(IllegalArgumentException.class,()->service.estimate(profile("F",165),new NavyMeasurementRequest(75,33,null)));
        assertThrows(IllegalArgumentException.class,()->service.estimate(profile("M",180),new NavyMeasurementRequest(35,38,null)));
    }

    private ProfileDto profile(String sex,double height){return new ProfileDto(30,sex,height,75,"MODERATE","MAINTAIN",3,30,"GYM","NONE",null);}
}

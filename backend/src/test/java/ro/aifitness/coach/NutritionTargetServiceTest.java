package ro.aifitness.coach;

import static org.junit.jupiter.api.Assertions.*;
import java.util.List;
import org.junit.jupiter.api.Test;
import ro.aifitness.coach.dto.ProfileDto;
import ro.aifitness.coach.service.NutritionTargetService;

class NutritionTargetServiceTest {
    private final NutritionTargetService service = new NutritionTargetService();

    @Test void mifflinTargetsUseExpectedValuesAndMacrosAddUp() {
        var target = service.calculate(profile(30,"M",80,180,"MAINTAIN",null,null,null,false,false,false));
        assertEquals(1780.0, target.bmr(), .1);
        assertEquals(2670.0, target.tdee(), .1);
        assertEquals(2670, target.calories());
        assertEquals(target.calories(), target.proteinG()*4+target.fatG()*9+target.carbsG()*4, .5);
    }

    @Test void katchUsesKnownBodyFatAndMinimumCaloriesAreApplied() {
        var target = service.calculate(profile(45,"F",65,165,"LOSE",null,null,30.0,false,false,false));
        assertEquals("Katch-McArdle",target.method());
        assertTrue(target.calories() >= Math.max(target.bmr(),1200));
        assertTrue(target.fatG() >= 65*.6);
    }

    @Test void unsafeProfilesAndUnrealisticTargetsAreBlocked() {
        var pregnant = profile(29,"F",70,165,"LOSE",null,null,null,true,false,false);
        assertFalse(service.blockingReasons(pregnant).isEmpty());
        var fast = new ProfileDto(30,"M",180,80,"MODERATE","LOSE",3,30,"GYM","NONE",null,65.0,2,null,false,false,false,null);
        List<String> reasons = service.blockingReasons(fast);
        assertTrue(reasons.stream().anyMatch(x -> x.contains("Ritmul")));
    }

    private ProfileDto profile(int age,String sex,double weight,double height,String goal,Double target,Integer weeks,Double bodyFat,boolean pregnant,boolean condition,boolean history){
        return new ProfileDto(age,sex,height,weight,"MODERATE",goal,3,30,"GYM","NONE",null,target,weeks,bodyFat,pregnant,condition,history,null);
    }
}

package ro.aifitness.coach;

import static org.junit.jupiter.api.Assertions.*;
import java.util.List;
import org.junit.jupiter.api.Test;
import ro.aifitness.coach.dto.*;
import ro.aifitness.coach.service.NutritionPlanValidator;

class NutritionPlanValidatorTest {
    private final NutritionPlanValidator validator=new NutritionPlanValidator();
    private final NutritionTargetsDto target=new NutritionTargetsDto(2000,100,60,335,1600,2000,"test");

    @Test void sevenPercentCaloriesAndTenPercentProteinAreThresholds() {
        var issues=validator.validate(List.of(day(2150,111,threeMeals())),target);
        assertTrue(issues.stream().anyMatch(i->i.code().equals("CALORIE_TARGET_DEVIATION")));
        assertTrue(issues.stream().anyMatch(i->i.code().equals("PROTEIN_TARGET_DEVIATION")));
        assertFalse(issues.stream().anyMatch(i->"BLOCK".equals(i.severity())));
    }

    @Test void deviationAboveTwentyFivePercentBlocks() {
        var issues=validator.validate(List.of(day(2510,100,threeMeals())),target);
        assertTrue(issues.stream().anyMatch(i->i.code().equals("CALORIE_TARGET_BLOCK")&&"BLOCK".equals(i.severity())));
    }

    @Test void mealCountAndSlotPortionAreValidated() {
        var tooFew=validator.validate(List.of(day(2000,100,List.of(new MealDto("BREAKFAST",List.of(),new NutrientsDto(2000,100,335,60))))),target);
        assertTrue(tooFew.stream().anyMatch(i->i.code().equals("MEAL_COUNT")));
        var oversized=new MealDto("BREAKFAST",List.of(new MealItemDto("1","Oats",800,null,new NutrientsDto(2000,100,335,60))),new NutrientsDto(2000,100,335,60));
        assertTrue(validator.validate(List.of(day(2000,100,List.of(oversized,threeMeals().get(1),threeMeals().get(2)))),target).stream().anyMatch(i->i.code().equals("PORTION_OUT_OF_RANGE")));
    }

    private List<MealDto> threeMeals(){return List.of(new MealDto("BREAKFAST",List.of(),new NutrientsDto(500,25,60,10)),new MealDto("LUNCH",List.of(),new NutrientsDto(800,40,100,20)),new MealDto("DINNER",List.of(),new NutrientsDto(700,35,100,30)));}
    private MealDayDto day(double kcal,double protein,List<MealDto> meals){return new MealDayDto(1,null,meals,new NutrientsDto(kcal,protein,335,60));}
}

package ro.aifitness.coach.controller;
import ro.aifitness.coach.dto.*;
import ro.aifitness.coach.service.FoodPreferenceService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
@RestController @RequestMapping("/api/food-preferences")
public class FoodPreferenceController {
 private final FoodPreferenceService preferences;
 public FoodPreferenceController(FoodPreferenceService preferences){this.preferences=preferences;}
 @GetMapping("/questionnaire") public PreferenceQuestionnaireDto questionnaire(@AuthenticationPrincipal Jwt jwt){return preferences.questionnaire(jwt.getSubject());}
 @GetMapping("/answers") public PreferenceAnswersResponseDto answers(@AuthenticationPrincipal Jwt jwt){return preferences.answers(jwt.getSubject());}
 @PutMapping("/answers") public PreferenceAnswersResponseDto save(@AuthenticationPrincipal Jwt jwt,@RequestBody PreferenceAnswersRequestDto request){return preferences.saveAnswers(jwt.getSubject(),request);}
}

package ro.aifitness.coach.service;
import ro.aifitness.coach.dto.*;
public interface FoodPreferenceService {
 PreferenceQuestionnaireDto questionnaire(String userEmail);
 PreferenceAnswersResponseDto answers(String userEmail);
 PreferenceAnswersResponseDto saveAnswers(String userEmail,PreferenceAnswersRequestDto request);
}

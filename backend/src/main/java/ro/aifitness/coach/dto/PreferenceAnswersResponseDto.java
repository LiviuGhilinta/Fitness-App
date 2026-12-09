package ro.aifitness.coach.dto;
import java.util.List;
public record PreferenceAnswersResponseDto(boolean saved,int answeredCount,List<PreferenceAnswerItemDto> answers,PreferenceClassificationDto classification) {}

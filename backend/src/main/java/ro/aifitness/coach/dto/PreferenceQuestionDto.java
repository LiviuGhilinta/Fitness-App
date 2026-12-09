package ro.aifitness.coach.dto;
import java.util.List;
public record PreferenceQuestionDto(String id,String mealSlot,String question,List<PreferenceOptionDto> options) {}

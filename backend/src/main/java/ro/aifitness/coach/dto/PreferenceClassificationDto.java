package ro.aifitness.coach.dto;
import java.util.Map;
public record PreferenceClassificationDto(String source,Map<String,String> preferredCategories) {}

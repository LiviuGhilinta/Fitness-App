package ro.aifitness.coach.dto;

import java.util.List;

public record BodyCompositionEstimateDto(
        double bodyFatPercentage,
        String category,
        double confidence,
        String method,
        List<String> limitations
) {}

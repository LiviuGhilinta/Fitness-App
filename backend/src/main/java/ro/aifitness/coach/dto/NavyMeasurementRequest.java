package ro.aifitness.coach.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;

public record NavyMeasurementRequest(
        @DecimalMin("40") @DecimalMax("180") double waistCm,
        @DecimalMin("20") @DecimalMax("60") double neckCm,
        @DecimalMin("50") @DecimalMax("180") Double hipCm) {}

package ro.aifitness.coach.service;

import ro.aifitness.coach.dto.BodyCompositionEstimateDto;

public interface BodyCompositionService {
    BodyCompositionEstimateDto estimate(String userEmail, byte[] jpeg);
}

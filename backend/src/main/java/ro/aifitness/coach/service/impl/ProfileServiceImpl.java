package ro.aifitness.coach.service.impl;

import java.util.Objects;
import java.util.Optional;
import org.springframework.stereotype.Service;
import ro.aifitness.coach.dto.ProfileDto;
import ro.aifitness.coach.entity.ProfileEntity;
import ro.aifitness.coach.repository.ProfileRepository;
import ro.aifitness.coach.service.ProfileService;

@Service
public class ProfileServiceImpl implements ProfileService {
    private final ProfileRepository profiles;

    public ProfileServiceImpl(ProfileRepository profiles) {
        this.profiles = profiles;
    }

    @Override
    public ProfileDto save(String email, ProfileDto dto) {
        if ("M".equals(dto.sex()) && Boolean.TRUE.equals(dto.pregnancyOrNursing())) {
            throw new IllegalArgumentException("Opțiunea sarcină sau alăptare nu este disponibilă pentru profilul masculin.");
        }
        ProfileEntity entity = profiles.findByUserEmail(email)
                .orElseGet(() -> new ProfileEntity(email));
        entity.update(dto.age(), dto.sex(), dto.heightCm(), dto.weightKg(), dto.activity(), dto.goal(),
                dto.daysPerWeek(), dto.minutesPerSession(), dto.equipment(), dto.diet(),
                Objects.toString(dto.limitations(), ""), dto.targetWeightKg(), dto.targetWeeks(),
                dto.bodyFatPercentage(), dto.pregnancyOrNursing(), dto.medicalCondition(),
                dto.eatingDisorderHistory(), dto.allergies());
        profiles.save(entity);
        return dto;
    }

    @Override
    public Optional<ProfileDto> find(String email) {
        return profiles.findByUserEmail(email).map(entity -> new ProfileDto(entity.getAge(), entity.getSex(),
                entity.getHeightCm(), entity.getWeightKg(), entity.getActivity(), entity.getGoal(),
                entity.getDaysPerWeek(), entity.getMinutesPerSession(), entity.getEquipment(),
                entity.getDiet(), entity.getLimitations(), entity.getTargetWeightKg(), entity.getTargetWeeks(),
                entity.getBodyFatPercentage(), entity.getPregnancyOrNursing(), entity.getMedicalCondition(),
                entity.getEatingDisorderHistory(), entity.getAllergies()));
    }
}

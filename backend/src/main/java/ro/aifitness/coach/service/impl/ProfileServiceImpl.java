package ro.aifitness.coach.service.impl;
import ro.aifitness.coach.dto.ProfileDto;import ro.aifitness.coach.entity.ProfileEntity;import ro.aifitness.coach.repository.ProfileRepository;import ro.aifitness.coach.service.ProfileService;import org.springframework.stereotype.Service;import java.util.*;
@Service public class ProfileServiceImpl implements ProfileService{
 private final ProfileRepository profiles;public ProfileServiceImpl(ProfileRepository p){profiles=p;}
 public ProfileDto save(String email,ProfileDto d){ProfileEntity e=profiles.findByUserEmail(email).orElseGet(()->new ProfileEntity(email));e.update(d.age(),d.sex(),d.heightCm(),d.weightKg(),d.activity(),d.goal(),d.daysPerWeek(),d.minutesPerSession(),d.equipment(),d.diet(),Objects.toString(d.limitations(),""));profiles.save(e);return d;}
 public Optional<ProfileDto> find(String email){return profiles.findByUserEmail(email).map(e->new ProfileDto(e.getAge(),e.getSex(),e.getHeightCm(),e.getWeightKg(),e.getActivity(),e.getGoal(),e.getDaysPerWeek(),e.getMinutesPerSession(),e.getEquipment(),e.getDiet(),e.getLimitations()));}
}
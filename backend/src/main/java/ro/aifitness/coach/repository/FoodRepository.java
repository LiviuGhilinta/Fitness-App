package ro.aifitness.coach.repository;import ro.aifitness.coach.dto.FoodDto;import java.util.List;
public interface FoodRepository {List<FoodDto> findCandidates(String goal,String diet,String limitations);List<FoodDto> findByIds(List<String> ids,String diet,String limitations);boolean isAvailable();}

package ro.aifitness.coach.service.impl;
import ro.aifitness.coach.dto.*;
import ro.aifitness.coach.entity.*;
import ro.aifitness.coach.repository.*;
import ro.aifitness.coach.service.FoodPreferenceService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClient;
import java.util.*;
import java.util.regex.*;
import java.util.stream.Collectors;
@Service
public class FoodPreferenceServiceImpl implements FoodPreferenceService {
 private static final List<String> MEAL_SLOTS=List.of("BREAKFAST","LUNCH","DINNER");
 private final FoodRepository foods;private final FoodPreferenceAnswerRepository answers;private final FoodPreferenceSummaryRepository summaries;private final ProfileRepository profiles;private final RestClient ollama;private final String model;
 public FoodPreferenceServiceImpl(FoodRepository foods,FoodPreferenceAnswerRepository answers,FoodPreferenceSummaryRepository summaries,ProfileRepository profiles,@Value("${app.ollama-base-url}")String url,@Value("${app.ollama-model}")String model){this.foods=foods;this.answers=answers;this.summaries=summaries;this.profiles=profiles;this.model=model;this.ollama=RestClient.builder().baseUrl(url).build();}
 @Override public PreferenceQuestionnaireDto questionnaire(String userEmail){
  ProfileEntity profile=profiles.findByUserEmail(userEmail).orElseThrow(()->new IllegalArgumentException("Complete your profile before starting the food preference questionnaire."));
  List<PreferenceQuestionDto> result=new ArrayList<>();
  var catalog = MealCatalog.load(foods, profile.getDiet(), profile.getLimitations());
  for (String slot : MEAL_SLOTS) {
   var pairs = MealCatalog.pairs(catalog.get(slot));
   String meal = switch (slot) { case "BREAKFAST" -> "micul dejun"; case "LUNCH" -> "prânz"; default -> "cină"; };
   for (int i = 0; i < pairs.size(); i++) {
    var options = pairs.get(i).stream().map(this::option).toList();
    String id = "MEAL-" + slot + "-" + String.format(Locale.ROOT, "%02d", i + 1);
    result.add(new PreferenceQuestionDto(id, slot, "Ce ai alege pentru " + meal + "?", options));
   }
  }
  return new PreferenceQuestionnaireDto(List.copyOf(result));
 }
 private PreferenceOptionDto option(FoodDto food){return new PreferenceOptionDto(Long.parseLong(food.foodId()),food.name(),"Preparat complet",food.category(),null,new NutrientsDto(food.kcal(),food.proteinG(),food.carbsG(),food.fatG()));}
 @Override public PreferenceAnswersResponseDto answers(String userEmail){
  List<FoodPreferenceAnswerEntity> saved=answers.findAllByUserEmailOrderByQuestionId(userEmail);
  List<PreferenceAnswerItemDto> values=saved.stream().map(a->new PreferenceAnswerItemDto(a.getQuestionId(),Long.parseLong(a.getSelectedFoodId()))).toList();
  PreferenceClassificationDto classification=summaries.findByUserEmail(userEmail).map(s->classification(s.getSource(),s.getBreakfastCategory(),s.getLunchCategory(),s.getDinnerCategory())).orElse(null);
  return new PreferenceAnswersResponseDto(!saved.isEmpty(),saved.size(),values,classification);
 }
 @Override @Transactional public PreferenceAnswersResponseDto saveAnswers(String userEmail,PreferenceAnswersRequestDto request){
  if(request==null||request.answers()==null||request.answers().size()!=30)throw new IllegalArgumentException("Exactly 30 food preference answers are required.");
  Map<String,PreferenceQuestionDto> questions=questionnaire(userEmail).questions().stream().collect(Collectors.toMap(PreferenceQuestionDto::id,q->q));
  Map<String,PreferenceAnswerItemDto> submitted=new HashMap<>();
  for(PreferenceAnswerItemDto answer:request.answers()){
   if(answer==null||answer.questionId()==null||answer.foodId()==null||submitted.putIfAbsent(answer.questionId(),answer)!=null)throw new IllegalArgumentException("Each questionnaire item must be answered once.");
   PreferenceQuestionDto question=questions.get(answer.questionId());
   if(question==null||question.options().stream().noneMatch(o->o.foodId().equals(answer.foodId())))throw new IllegalArgumentException("Selected food does not belong to that question.");
  }
  if(!submitted.keySet().equals(questions.keySet()))throw new IllegalArgumentException("Answers must include every breakfast, lunch, and dinner question.");
  Map<String,List<String>> selectedGroups=new LinkedHashMap<>();Map<String,List<String>> selectedFoods=new LinkedHashMap<>();MEAL_SLOTS.forEach(slot->{selectedGroups.put(slot,new ArrayList<>());selectedFoods.put(slot,new ArrayList<>());});
  List<FoodPreferenceAnswerEntity> rows=new ArrayList<>();
  for(PreferenceQuestionDto question:questions.values()){
   PreferenceAnswerItemDto answer=submitted.get(question.id());
   PreferenceOptionDto selected=question.options().stream().filter(o->o.foodId().equals(answer.foodId())).findFirst().orElseThrow();
   PreferenceOptionDto alternative=question.options().stream().filter(o->!o.foodId().equals(answer.foodId())).findFirst().orElseThrow();
   String group=selected.preferenceGroup();selectedGroups.get(question.mealSlot()).add(group);selectedFoods.get(question.mealSlot()).add(selected.name()+" ["+group+"]");
   rows.add(new FoodPreferenceAnswerEntity(userEmail,question.id(),question.mealSlot(),selected.foodId().toString(),selected.name(),group,alternative.foodId().toString()));
  }
  ClassificationResult classified=classify(selectedGroups,selectedFoods);
  answers.deleteByUserEmail(userEmail);answers.saveAll(rows);
  FoodPreferenceSummaryEntity summary=summaries.findByUserEmail(userEmail).orElseGet(()->new FoodPreferenceSummaryEntity(userEmail,null,null,null,"DETERMINISTIC"));
  Map<String,String> groups=classified.groups();summary.update(groups.get("BREAKFAST"),groups.get("LUNCH"),groups.get("DINNER"),classified.source());summaries.save(summary);
  List<PreferenceAnswerItemDto> result=rows.stream().map(a->new PreferenceAnswerItemDto(a.getQuestionId(),Long.parseLong(a.getSelectedFoodId()))).toList();
  return new PreferenceAnswersResponseDto(true,result.size(),result,classification(classified.source(),groups.get("BREAKFAST"),groups.get("LUNCH"),groups.get("DINNER")));
 }
 private ClassificationResult classify(Map<String,List<String>> selected,Map<String,List<String>> selectedFoods){
  Map<String,Map<String,Long>> counts=new LinkedHashMap<>();Map<String,String> fallback=new LinkedHashMap<>();
  for(String slot:MEAL_SLOTS){Map<String,Long> slotCounts=selected.get(slot).stream().collect(Collectors.groupingBy(x->x,TreeMap::new,Collectors.counting()));counts.put(slot,slotCounts);fallback.put(slot,slotCounts.entrySet().stream().sorted(Map.Entry.<String,Long>comparingByValue().reversed().thenComparing(Map.Entry.comparingByKey())).map(Map.Entry::getKey).findFirst().orElse("CEREALE"));}
  Map<String,String> ai=askOllama(counts,selectedFoods);
  if(ai==null)return new ClassificationResult("DETERMINISTIC",fallback);
  return new ClassificationResult("OLLAMA",ai);
 }
 private Map<String,String> askOllama(Map<String,Map<String,Long>> counts,Map<String,List<String>> selectedFoods){
  try{
   String prompt="Clasifică preferințele declarate în chestionar. Valorile sunt numărători ponderate ale alimentelor alese, nu afirmații despre sănătate. Pentru fiecare slot alege un singur grup dominant dintre grupurile cu număr > 0 din date. Nu formula afirmații medicale sau nutriționale. Răspunde strict JSON cu cheile BREAKFAST, LUNCH, DINNER și valori numai din grupurile primite. Numărători pe slot: "+counts+" Alimentele selectate, cu grupurile normalizate: "+selectedFoods;
   Map<?,?> response=ollama.post().uri("/api/generate").body(Map.of("model",model,"prompt",prompt,"stream",false,"options",Map.of("temperature",0.0))).retrieve().body(Map.class);
   String text=Objects.toString(response==null?null:response.get("response"),"");
   Map<String,String> result=new LinkedHashMap<>();
   for(String slot:MEAL_SLOTS){Matcher m=Pattern.compile("(?i)\\\""+slot+"\\\"\\s*:\\s*\\\"([A-Z_]+)\\\"").matcher(text);if(!m.find())return null;String group=m.group(1).toUpperCase(Locale.ROOT);if(!counts.get(slot).containsKey(group))return null;result.put(slot,group);}
   return result;
  }catch(Exception e){return null;}
 }
 private PreferenceClassificationDto classification(String source,String breakfast,String lunch,String dinner){Map<String,String> m=new LinkedHashMap<>();m.put("BREAKFAST",breakfast);m.put("LUNCH",lunch);m.put("DINNER",dinner);return new PreferenceClassificationDto(source,m);}
 private record ClassificationResult(String source,Map<String,String> groups){}
}

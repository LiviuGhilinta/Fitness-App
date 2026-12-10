package ro.aifitness.coach.service.impl;
import ro.aifitness.coach.dto.*;
import ro.aifitness.coach.entity.PlanEntity;
import ro.aifitness.coach.repository.*;
import ro.aifitness.coach.service.FitnessPlanService;
import ro.aifitness.coach.service.NutritionTargetService;
import ro.aifitness.coach.service.NutritionSafetyException;
import ro.aifitness.coach.service.NutritionPlanValidator;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.ObjectMapper;
import java.util.*;
import java.util.function.BiConsumer;
@Service public class FitnessPlanServiceImpl implements FitnessPlanService{
 private final SemanticMealRetriever retrieval;
 private final ObjectMapper json; private final NutritionTargetService nutritionTargets; private final NutritionPlanValidator planValidator;
 private final FoodRepository foods;private final PlanRepository plans;private final FoodPreferenceSummaryRepository preferences;private final RestClient ollama;private final String model;
 public FitnessPlanServiceImpl(SemanticMealRetriever retrieval,FoodRepository f,PlanRepository p,FoodPreferenceSummaryRepository preferences,ObjectMapper json,NutritionTargetService nutritionTargets,NutritionPlanValidator planValidator,@Value("${app.ollama-base-url}")String url,@Value("${app.ollama-model}")String m ){this.retrieval=retrieval;this.json=json;this.nutritionTargets=nutritionTargets;this.planValidator=planValidator;foods=f;plans=p;this.preferences=preferences;model=m;ollama=RestClient.builder().baseUrl(url).build();}
 @Override public PlanResponseDto generate(String email,ProfileDto p){return generate(email,p,1,(percent,stage)->{});}
 @Override public PlanResponseDto generate(String email,ProfileDto p,int periodDays,BiConsumer<Integer,String> progress){
  if(periodDays!=1&&periodDays!=7)throw new IllegalArgumentException("periodDays must be 1 or 7");
  progress.accept(5,"CALCULATING_TARGETS");
  List<String> blocked=nutritionTargets.blockingReasons(p);if(!blocked.isEmpty())throw new NutritionSafetyException(blocked);
  double bmi=ro.aifitness.coach.service.BodyMassIndex.calculate(p.weightKg(),p.heightCm());
  NutritionTargetsDto targets=nutritionTargets.calculate(p);int kcal=targets.calories();
  progress.accept(20,"SELECTING_FOODS");
  String restrictions=combine(p.limitations(),p.allergies());
  List<FoodDto> candidates=foods.findCandidates(p.goal(),p.diet(),restrictions);
  if(candidates.isEmpty())throw new IllegalStateException("No compatible foods were found in the SQLite database.");
  List<FoodDto> context=candidates.stream().limit(12).toList();
  Map<String,String> preferredCategories=new HashMap<>();
  preferences.findByUserEmail(email).ifPresent(saved->{if(saved.getBreakfastCategory()!=null)preferredCategories.put("BREAKFAST",saved.getBreakfastCategory());if(saved.getLunchCategory()!=null)preferredCategories.put("LUNCH",saved.getLunchCategory());if(saved.getDinnerCategory()!=null)preferredCategories.put("DINNER",saved.getDinnerCategory());});
  progress.accept(40,"GENERATING_GUIDANCE");
  
  progress.accept(68,"BUILDING_MEAL_PLAN");
  List<MealDayDto> mealPlan=buildMealPlan(periodDays,targets,candidates,preferredCategories,retrieval.rank(MealCatalog.load(foods,p.diet(),restrictions),preferredCategories,p.diet()));
  List<DailyTotalsDto> dailyTotals=mealPlan.stream().map(d->new DailyTotalsDto(d.day(),d.totals().kcal(),d.totals().proteinG(),d.totals().carbsG(),d.totals().fatG())).toList();
  List<PlanIssueDto> issues=planValidator.validate(mealPlan,targets);
  if(issues.stream().anyMatch(issue->"BLOCK".equals(issue.severity())))throw new NutritionSafetyException(List.of("Validarea planului a detectat porții, totaluri sau număr de mese în afara limitelor.","Nu am salvat planul."));
  var menuContext = mealPlan.stream().flatMap(day -> day.meals().stream())
          .flatMap(meal -> meal.items().stream()).map(MealItemDto::name).distinct().toList();
  String answer = ask(p, bmi, kcal, menuContext);
  boolean ai = answer != null && safe(answer, p);
  String plan = ai ? answer : fallback(p, kcal);
  progress.accept(92,"SAVING_PLAN");
  PlanEntity entity=new PlanEntity(email,plan,bmi,kcal,p.goal());
  List<String> notes=new ArrayList<>();if(bmi<18.5)notes.add("IMC sub 18,5: consultă medic/dietetician.");if(bmi>=30)notes.add("IMC peste 30: începe cu efort cu impact redus.");if(p.limitations()!=null&&!p.limitations().isBlank())notes.add("Respectă limitările și oprește exercițiul dacă apare durere.");notes.add("Țintele de energie și macronutrienți sunt estimări orientative; nu sunt sfat medical.");notes.add("Proteinele sunt calculate la 2 g/kg; la IMC ridicat și compoziție corporală introdusă manual se folosește masa slabă.");notes.add("Grăsimile au un prag tehnic minim de 0,6 g/kg și 20% din energia zilnică; carbohidrații primesc energia rămasă.");notes.add("Macro-urile sunt convertite cu 4 kcal/g pentru proteine și carbohidrați și 9 kcal/g pentru grăsimi.");if(kcal<=Math.max(targets.bmr(),p.sex().equals("M")?1500:1200)+1)notes.add("Ținta energetică a fost plafonată la minimul prudent configurat pentru a evita o restricție mai mare.");if(p.targetWeightKg()!=null)notes.add("Termenul și ritmul de schimbare sunt limitate; regula de 7.700 kcal/kg este aproximativă și corpul se adaptează diferit.");notes.add("Valorile alimentare sunt recalculate din baza locală; verifică etichetele produselor pentru alergeni.");
  PlanResponseDto result=new PlanResponseDto(entity.getId(),round(bmi),ro.aifitness.coach.service.BodyMassIndex.category(bmi),kcal,plan,ai?model:"plan determinist",ai,context,notes,periodDays,mealPlan,dailyTotals,targets,issues,List.of());
  entity.setStructuredPlan(json.writeValueAsString(result));
  plans.save(entity);
  return result;
 }
 @Override public Optional<PlanResponseDto> latest(String email){
  return plans.findFirstByUserEmailAndStructuredPlanIsNotNullOrderByCreatedAtDescIdDesc(email)
      .map(entity -> json.readValue(entity.getStructuredPlan(), PlanResponseDto.class));
 }
 public List<PlanHistoryDto> history(String email){return plans.findTop10ByUserEmailOrderByCreatedAtDesc(email).stream().map(p->new PlanHistoryDto(p.id(),p.goal(),round(p.bmi()),p.estimatedCalories(),p.createdAt())).toList();}
 private List<MealDayDto> buildMealPlan(int days,NutritionTargetsDto targets,List<FoodDto> foods,Map<String,String> preferredCategories, Map<String,List<FoodDto>> catalog) {
  List<String> slots = List.of("BREAKFAST", "LUNCH", "DINNER");
  Map<String,List<FoodDto>> ranked = new HashMap<>();
  for (String slot : slots) {
   String preferred = preferredCategories.get(slot);
   var dishes = catalog.get(slot).stream()
       .sorted(Comparator.comparingInt(dish -> dish.category().equals(preferred) ? 0 : 1)).toList();
   if (dishes.isEmpty()) throw new IllegalStateException("Lipsesc preparate compatibile pentru " + slot);
   ranked.put(slot, dishes);
  }
  var snacks = foods.stream().filter(f -> has(Objects.toString(f.category(),"").toLowerCase(Locale.ROOT),"fruit","nut","dairy","vegetable")).toList();
  if (snacks.isEmpty()) snacks = foods;
  double[] shares = {0.25, 0.35, 0.30};
  List<MealDayDto> result = new ArrayList<>();
  Map<String,Set<String>> used = new HashMap<>();
  for (int index = 0; index < days; index++) {
   List<MealDto> meals = new ArrayList<>();
   for (int i = 0; i < slots.size(); i++) {
    String slot = slots.get(i);
    var options = ranked.get(slot);
    var previous = used.computeIfAbsent(slot, key -> new HashSet<>());
    if (previous.size() >= options.size()) previous.clear();
    FoodDto chosen=selectDish(options.stream().filter(f -> !previous.contains(f.foodId())).toList(),targets.calories()*shares[i],targets.proteinG()*shares[i]);
    previous.add(chosen.foodId());
    var item = portion(chosen, targets.calories() * shares[i], 1, 150, 750);
    meals.add(new MealDto(slot, List.of(item), item.nutrients()));
   }
   var snack = portion(selectDish(snacks,targets.calories()*0.10,targets.proteinG()*0.10), targets.calories() * 0.10, 1, 50, 350);
   meals.add(new MealDto("SNACK", List.of(snack), snack.nutrients()));
   result.add(new MealDayDto(index + 1, null, List.copyOf(meals), sum(meals.stream().map(MealDto::totals).toList())));
  }
  return List.copyOf(result);
 }
 private FoodDto selectDish(List<FoodDto> options,double kcal,double protein){
  return options.stream().min(Comparator.comparingDouble(food->{double grams=food.kcal()>0?Math.max(150,Math.min(750,kcal*100/food.kcal())):100;double scale=grams/100;double kcalError=Math.abs(food.kcal()*scale-kcal)/Math.max(1,kcal);double proteinError=Math.abs(food.proteinG()*scale-protein)/Math.max(1,protein);return kcalError+proteinError;})).orElseThrow();
 }
 private MealItemDto portion(FoodDto f,double targetKcal,double allocation,double minGrams,double maxGrams){double grams=f.kcal()>0?targetKcal*allocation*100.0/f.kcal():100.0;grams=Math.max(minGrams,Math.min(maxGrams,grams));grams=Math.round(grams/5.0)*5.0;double ratio=grams/100.0;return new MealItemDto(f.foodId(),f.name(),grams,null,new NutrientsDto(round(f.kcal()*ratio),round(f.proteinG()*ratio),round(f.carbsG()*ratio),round(f.fatG()*ratio)));}
 private NutrientsDto sum(List<NutrientsDto> values){return new NutrientsDto(round(values.stream().mapToDouble(NutrientsDto::kcal).sum()),round(values.stream().mapToDouble(NutrientsDto::proteinG).sum()),round(values.stream().mapToDouble(NutrientsDto::carbsG).sum()),round(values.stream().mapToDouble(NutrientsDto::fatG).sum()));}
 private String ask(ProfileDto p,double bmi,int kcal,List<String> menuContext){try{String prompt="Răspunde în română cu o explicație scurtă și recomandări de exerciții (seturi, repetări, pauze) pentru profilul de fitness de mai jos. Explică pe scurt o alegere din meniul recuperat din catalogul SQLite. Folosește exclusiv preparatele din context, fără a adăuga mese, alimente sau valori nutritive. Meniu: "+menuContext+". Nu înlocui sfatul medical. Profil: "+p+"; IMC estimat "+round(bmi)+"; reper caloric estimativ "+kcal+" kcal/zi.";Map<?,?> r=ollama.post().uri("/api/generate").body(Map.of("model",model,"prompt",prompt,"stream",false,"options",Map.of("temperature",0.3))).retrieve().body(Map.class);Object value=r==null?null:r.get("response");String a=Objects.toString(value,"").trim();return a.isBlank()?null:a;}catch(Exception e){return null;}}
 private boolean safe(String a,ProfileDto p){String s=a.toLowerCase(Locale.ROOT),l=combine(p.limitations(),p.allergies()).toLowerCase(Locale.ROOT);if(l.contains("genunch")&&has(s,"genuflex","squat","jump","săritur","burpee"))return false;if((l.contains("spate")||l.contains("lombar"))&&has(s,"deadlift","îndrept"))return false;if((p.diet().equals("VEGAN")||p.diet().equals("VEGETARIAN"))&&has(s,"pui","vită","porc","pește","somon"))return false;if(p.diet().equals("VEGAN")&&has(s,"ou","lapte","brânză","iaurt"))return false;if(has(s,"vindecă","diagnostichează","înlocuiește medicamentul","garantat medical"))return false;return true;}
 private String fallback(ProfileDto p,int kcal){String ex=p.equipment().equals("GYM")?"presă la piept, ramat la cablu":p.equipment().equals("HOME_DUMBBELLS")?"împins cu gantere, ramat":"flotări la perete, ridicări de pe scaun";String l=Objects.toString(p.limitations(),"").toLowerCase(Locale.ROOT);if(l.contains("genunch"))ex="împins la perete și mișcări fără durere";if(l.contains("spate")||l.contains("lombar"))ex="mers ușor și exerciții fără flexia trunchiului";return "Recomandări orientative de antrenament: "+p.daysPerWeek()+" sesiuni × "+p.minutesPerSession()+" min/săptămână. Încălzire 5 min; 2–3 serii × 8–12 repetări: "+ex+"; pauză 60–90 sec. Oprește-te la durere. Reper estimativ "+kcal+" kcal/zi.";}
 private String combine(String a,String b){String left=Objects.toString(a,"").trim(),right=Objects.toString(b,"").trim();return left.isEmpty()?right:right.isEmpty()?left:left+", "+right;}
 private boolean has(String s,String...w){for(String x:w)if(s.contains(x))return true;return false;}private double round(double n){return Math.round(n*10)/10.0;}
}

package ro.aifitness.coach.service.impl;
import ro.aifitness.coach.dto.*;
import ro.aifitness.coach.service.*;
import org.springframework.stereotype.Service;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.*;
import java.util.function.BiConsumer;
@Service
public class PlanJobServiceImpl implements PlanJobService {
 private final FitnessPlanService plans;
 private final ConcurrentMap<String,State> jobs=new ConcurrentHashMap<>();
 public PlanJobServiceImpl(FitnessPlanService plans){this.plans=plans;}
 @Override public PlanJobResponseDto start(String email,PlanGenerationRequest request){
  if(request.periodDays()!=1&&request.periodDays()!=7)throw new IllegalArgumentException("periodDays must be 1 or 7");
  String id=UUID.randomUUID().toString();Instant now=Instant.now();
  State initial=new State(id,email,"QUEUED",0,"QUEUED","Planul tău este în așteptare.",now,now,null,null);
  jobs.put(id,initial);
  CompletableFuture.runAsync(()->{
   try {
    BiConsumer<Integer,String> progress=(pct,stage)->update(id,"PROCESSING",pct,stage,messageFor(stage),null,null);
    PlanResponseDto plan=plans.generate(email,request.profile(),request.periodDays(),progress);
    update(id,"COMPLETED",100,"COMPLETED","Planul tău este gata.",plan,null);
   } catch(Exception e) {
    update(id,"FAILED",100,"FAILED","Generarea planului nu a putut fi finalizată.",null,userError(e));
   }
  });
  return view(initial);
 }
 @Override public PlanJobResponseDto poll(String email,String jobId){
  State state=jobs.get(jobId);
  if(state==null||!state.owner().equals(email))return null;
  return view(state);
 }
 private void update(String id,String status,int percent,String stage,String message,PlanResponseDto plan,String error){
  jobs.computeIfPresent(id,(key,current)->new State(current.id(),current.owner(),status,percent,stage,message,current.createdAt(),Instant.now(),plan,error));
 }
 private PlanJobResponseDto view(State s){return new PlanJobResponseDto(s.id(),s.status(),s.percent(),s.stage(),s.message(),s.createdAt(),s.updatedAt(),s.plan(),s.error());}
  private String messageFor(String stage){return switch(stage){case "CALCULATING_TARGETS"->"Calculăm reperele zilnice.";case "SELECTING_FOODS"->"Alegem alimente compatibile din foods.sqlite.";case "GENERATING_GUIDANCE"->"Pregătim recomandările de exerciții.";case "BUILDING_MEAL_PLAN"->"Construim mesele și porțiile.";case "SAVING_PLAN"->"Salvăm planul generat.";default->"Procesăm planul tău.";};}
 private String userError(Exception e){if(e instanceof ro.aifitness.coach.service.NutritionSafetyException safety)return String.join(" ",safety.reasons());String m=java.util.Objects.toString(e.getMessage(),"").toLowerCase(java.util.Locale.ROOT);if(m.contains("no compatible foods"))return "Nu am găsit alimente compatibile cu preferințele selectate.";if(m.contains("sqlite"))return "Nu am putut citi foods.sqlite. Verifică calea bazei de alimente din application.properties.";if(m.contains("database")||m.contains("sql")||m.contains("constraint"))return "Nu am putut salva planul. Verifică baza de date a aplicației și încearcă din nou.";return "Generarea planului a eșuat. Verifică dacă backendul și Ollama sunt pornite, apoi încearcă din nou.";}
 private record State(String id,String owner,String status,int percent,String stage,String message,Instant createdAt,Instant updatedAt,PlanResponseDto plan,String error){}
}

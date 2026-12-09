package ro.aifitness.coach.repository;
import ro.aifitness.coach.dto.FoodDto;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Repository;
import java.nio.file.*;
import java.sql.*;
import java.util.*;
@Repository
public class SqliteFoodRepository implements FoodRepository {
 private final Path db;
 public SqliteFoodRepository(@Value("${app.foods-db-path}")String path){db=Path.of(path).toAbsolutePath().normalize();}
 @Override public boolean isAvailable(){return Files.isRegularFile(db);}
 @Override public List<FoodDto> findCandidates(String goal,String diet,String limitations){
  if(!isAvailable())return List.of();
  String preferred="LOSE".equals(goal)?"kcal ASC, protein_g DESC, fdc_id ASC":"protein_g DESC, kcal ASC, fdc_id ASC";
  String[] orders={preferred,"protein_g DESC, kcal ASC, fdc_id ASC","kcal ASC, protein_g DESC, fdc_id ASC"};
  Map<String,FoodDto> out=new LinkedHashMap<>();
  try(Connection c=connect();Statement s=c.createStatement()){
   s.execute("PRAGMA query_only=ON");
   for(String order:orders){String sql="SELECT fdc_id,description,category,kcal,protein_g,carbs_g,fat_g FROM foods WHERE healthy_group=1 AND kcal IS NOT NULL AND protein_g IS NOT NULL AND carbs_g IS NOT NULL AND fat_g IS NOT NULL ORDER BY "+order+" LIMIT 2500";
    try(ResultSet r=s.executeQuery(sql)){int accepted=0;while(r.next()&&accepted<250){FoodDto f=map(r);if(allowed(f,diet,limitations)){out.putIfAbsent(f.foodId(),f);accepted++;}}}
   }
  }catch(SQLException e){throw new IllegalStateException("SQLite food retrieval failed",e);}
  return List.copyOf(out.values());
 }
 @Override public List<FoodDto> findByIds(List<String> ids,String diet,String limitations){
  if(ids==null||ids.isEmpty()||!isAvailable())return List.of();
  Map<String,FoodDto> found=new HashMap<>();String marks=String.join(",",Collections.nCopies(ids.size(),"?"));
  String sql="SELECT fdc_id,description,category,kcal,protein_g,carbs_g,fat_g FROM foods WHERE fdc_id IN ("+marks+") AND healthy_group=1 AND kcal IS NOT NULL AND protein_g IS NOT NULL AND carbs_g IS NOT NULL AND fat_g IS NOT NULL";
  try(Connection c=connect();PreparedStatement q=c.prepareStatement(sql)){for(int i=0;i<ids.size();i++)q.setString(i+1,ids.get(i));try(ResultSet r=q.executeQuery()){while(r.next()){FoodDto f=map(r);if(allowed(f,diet,limitations))found.put(f.foodId(),f);}}}catch(SQLException e){throw new IllegalStateException("SQLite food retrieval failed",e);}
  return ids.stream().map(found::get).filter(Objects::nonNull).toList();
 }
 private Connection connect()throws SQLException{Connection c=DriverManager.getConnection("jdbc:sqlite:"+db);try(Statement s=c.createStatement()){s.execute("PRAGMA query_only=ON");}return c;}
 private FoodDto map(ResultSet r)throws SQLException{return new FoodDto(r.getString(1),r.getString(2),r.getString(3),r.getDouble(4),r.getDouble(5),r.getDouble(6),r.getDouble(7));}
 private boolean allowed(FoodDto food,String diet,String limitations){
  String name = food.name().toLowerCase(Locale.ROOT);
  String s = name + " " + Objects.toString(food.category(), "").toLowerCase(Locale.ROOT);
  String l = java.text.Normalizer.normalize(Objects.toString(limitations, ""), java.text.Normalizer.Form.NFD)
          .replaceAll("\\p{M}+", "").toLowerCase(Locale.ROOT);
  if(("VEGAN".equals(diet)||"VEGETARIAN".equals(diet))&&has(s,"beef","pork","lamb","chicken","turkey","fish","salmon","tuna","meat","crab","shrimp"))return false;
  if(("VEGAN".equals(diet)||"DAIRY_FREE".equals(diet))&&has(s,"dairy","milk","cheese","yogurt","egg","whey","butter","cream","honey","casein"))return false;
  if ("GLUTEN_FREE".equals(diet)) {
   boolean knownPlainGrain = "169704".equals(food.foodId()) || "168917".equals(food.foodId());
   if (!knownPlainGrain && has(s,"wheat","barley","rye","gluten","pasta","bread","bulgur")) return false;
  }
  if(has(l,"nuci","arahide","peanut","almond","walnut","hazelnut","cashew","pistachio","alune","nut allergy","nuts allergy","tree nut")&&has(s,"peanut","almond","walnut","hazelnut","cashew","pistachio","acorn"))return false;
  if(has(l,"lactoz","lactose","lactate","dairy","lapte")&&has(s,"dairy","milk","cheese","yogurt","whey","casein"))return false;
  if(has(l,"ou allergy","egg allergy","allergy to egg","allergy to eggs","alergie ou","alergie la ou","alergie la oua")&&has(s,"egg"))return false;
  if(has(l,"peste allergy","fish allergy","shellfish allergy","allergy to fish","allergy to seafood","alergie peste","alergie la peste","seafood")&&has(s,"fish","salmon","tuna","crab","shrimp","seafood"))return false;
  return true;
 }
 private boolean containsAny(String s,String...terms){String v=Objects.toString(s,"").toLowerCase(Locale.ROOT);return has(v,terms);}
 private boolean has(String s,String...terms){for(String term:terms)if(s.contains(term))return true;return false;}
}

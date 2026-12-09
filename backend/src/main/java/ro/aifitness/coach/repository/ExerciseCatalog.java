package ro.aifitness.coach.repository;

import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.ObjectMapper;

@Repository
public class ExerciseCatalog {
    public record Entry(String id, String name, String bodyPart, String equipment, String target,
                        String instructions, String instructionsRo, Path image, Path gif, String attribution) {}

    // Romanian display names for the reviewed records. Equipment, target, instructions and media
    // always come from the matching local catalog entry.
    private static final Map<String,String> TITLES = Map.ofEntries(
            Map.entry("0659","Flotări la perete"), Map.entry("0662","Flotări"),
            Map.entry("1769","Flexii ale brațului din culcat lateral"),
            Map.entry("1772","Ridicarea trunchiului din sprijin pe brațe"),
            Map.entry("1428","Rotiri ale încheieturilor"), Map.entry("1373","Ridicări pe vârfuri"),
            Map.entry("3013","Ridicări de bazin de la sol"),
            Map.entry("2368","Genuflexiuni în poziție de fandare"), Map.entry("0276","Extensii alternative din culcat"),
            Map.entry("0274","Flexii abdominale la sol"), Map.entry("0294","Flexii cu gantere"),
            Map.entry("0293","Ramat cu gantere"), Map.entry("0355","Ridicări laterale cu o ganteră"),
            Map.entry("1678","Flexii ciocan cu gantere din șezut"), Map.entry("0396","Ridicări laterale din șezut"),
            Map.entry("1760","Genuflexiuni cu gantera la piept"), Map.entry("1379","Ridicări pe vârfuri cu gantere din șezut"),
            Map.entry("0577","Împins la aparat pentru piept"), Map.entry("0180","Ramat din șezut la cablu"),
            Map.entry("0602","Fluturări inverse la aparat"), Map.entry("0739","Presă pentru picioare la 45°"),
            Map.entry("0387","Ridicări alternative în față cu gantere din șezut"));

    private final Path root;
    private final ObjectMapper json;
    private Map<String,Entry> entries;

    public ExerciseCatalog(@Value("${app.exercises-path}") String root, ObjectMapper json) {
        this.root = Path.of(root).toAbsolutePath().normalize();
        this.json = json;
    }

    public synchronized Map<String,Entry> entries() {
        if (entries != null) return entries;
        var records = new TreeMap<String,Entry>();
        try (var input = Files.newInputStream(root.resolve("data/exercises.json"));
             var translations = new ClassPathResource("exercise-instructions-ro.json").getInputStream()) {
            var romanian = json.readTree(translations);
            for (var item : json.readTree(input)) {
                String id = item.path("id").asString("");
                if (!TITLES.containsKey(id)) continue;
                Path image = root.resolve(item.path("image").asString("")).normalize();
                Path gif = root.resolve(item.path("gif_url").asString("")).normalize();
                if (!image.startsWith(root.resolve("images")) || !gif.startsWith(root.resolve("videos"))
                        || !Files.isRegularFile(image) || !Files.isRegularFile(gif)) continue;
                String instructionsRo = romanian.path(id).asString("");
                if (instructionsRo.isBlank()) throw new IllegalStateException("Lipsește traducerea exercițiului " + id + ".");
                records.put(id, new Entry(id, TITLES.get(id), item.path("body_part").asString(),
                        item.path("equipment").asString(), item.path("target").asString(),
                        item.path("instructions").path("en").asString(), instructionsRo, image, gif,
                        item.path("attribution").asString()));
            }
        } catch (IOException | tools.jackson.core.JacksonException e) {
            throw new IllegalStateException("Catalogul de exerciții nu a putut fi citit. Verifică EXERCISES_PATH.", e);
        }
        if (records.isEmpty()) throw new IllegalStateException("Catalogul nu conține exerciții eligibile cu media locală.");
        entries = Collections.unmodifiableMap(records);
        return entries;
    }
}

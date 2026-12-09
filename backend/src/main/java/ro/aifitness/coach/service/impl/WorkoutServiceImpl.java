package ro.aifitness.coach.service.impl;

import java.nio.file.Files;
import java.nio.file.Path;
import java.security.*;
import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import ro.aifitness.coach.dto.*;
import ro.aifitness.coach.dto.WorkoutPlanDto.*;
import ro.aifitness.coach.entity.WorkoutPlanEntity;
import ro.aifitness.coach.repository.*;
import ro.aifitness.coach.repository.ExerciseCatalog.Entry;
import ro.aifitness.coach.service.*;
import tools.jackson.databind.*;

@Service
public class WorkoutServiceImpl implements WorkoutService {
    private enum Focus {
        FULL("Tot corpul"), UPPER("Tren superior"), LOWER("Tren inferior"),
        PUSH("Împins"), PULL("Tras");
        final String title;
        Focus(String title) { this.title = title; }
        boolean accepts(Entry e) {
            return switch (this) {
                case FULL -> true;
                case UPPER -> PUSH.accepts(e) || PULL.accepts(e);
                case LOWER -> Set.of("upper legs","lower legs").contains(e.bodyPart());
                case PUSH -> Set.of("pectorals","delts","triceps").contains(e.target()) && !e.id().equals("0602");
                case PULL -> Set.of("upper back","biceps","forearms").contains(e.target()) || e.id().equals("0602");
            };
        }
    }

    private enum Style {
        FULL_BODY("Full Body", Focus.FULL), UPPER_LOWER("Upper/Lower", Focus.UPPER, Focus.LOWER),
        PUSH_PULL_LEGS("Push/Pull/Legs", Focus.PUSH, Focus.PULL, Focus.LOWER);
        final String title;
        final List<Focus> cycle;
        Style(String title, Focus... cycle) { this.title = title; this.cycle = List.of(cycle); }
    }

    private record Session(int week, int day, Focus focus, List<Entry> candidates) {}
    private final WorkoutPlanRepository plans;
    private final ProfileService profiles;
    private final ExerciseCatalog catalog;
    private final WorkoutModel model;
    private final ObjectMapper json;

    public WorkoutServiceImpl(WorkoutPlanRepository plans, ProfileService profiles, ExerciseCatalog catalog,
                              WorkoutModel model, ObjectMapper json) {
        this.plans = plans;
        this.profiles = profiles;
        this.catalog = catalog;
        this.model = model;
        this.json = json;
    }

    @Override public WorkoutPlanDto generate(String email) {
        var profile = profiles.find(email).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Completează mai întâi profilul."));
        var candidates = WorkoutEligibility.candidates(profile, catalog.entries().values());
        if (candidates.isEmpty()) throw new IllegalArgumentException("Nu există exerciții eligibile pentru toate limitările și echipamentul din profil.");
        String category = BodyMassIndex.category(BodyMassIndex.calculate(profile.weightKg(), profile.heightCm()));
        List<Style> available = Arrays.stream(Style.values()).filter(style -> style.cycle.size() <= profile.daysPerWeek()
                && style.cycle.stream().allMatch(f -> candidates.stream().anyMatch(f::accepts))).toList();
        var classification = model.ask("""
                Clasifică profilul după IMC (Subponderal <18.5, Normoponderal <25, Supraponderal <30, altfel Obezitate)
                și estimează nivelul de activitate din profil. Alege un stil admis pentru fiecare dintre două săptămâni
                în funcție de obiectiv, activitate, timp, restricții și echipament. Returnează numai
                {"bmiCategory":"...","level":"BEGINNER|INTERMEDIATE|ADVANCED","styles":["...","..."]}.
                """, Map.of("profile",profile,"availableStyles",available));
        String level = level(profile, category, classification);
        var styles = new ArrayList<Style>();
        var schedule = new ArrayList<Session>();
        int cycleOffset = 0;
        for (int week = 1; week <= 2; week++) {
            Style fallback = level.equals("BEGINNER") ? Style.FULL_BODY : available.get(available.size()-1);
            String selected = classification.path("styles").path(week-1).asString("");
            Style style = available.stream().filter(s -> s.name().equals(selected)).findFirst().orElse(fallback);
            if (!styles.isEmpty() && styles.getLast() != style) cycleOffset = 0;
            styles.add(style);
            for (int i = 0; i < profile.daysPerWeek(); i++) {
                int day = 1 + i * 7 / profile.daysPerWeek();
                Focus focus = style.cycle.get((cycleOffset + i) % style.cycle.size());
                schedule.add(new Session(week, day, focus, candidates.stream().filter(focus::accepts).toList()));
            }
            cycleOffset += profile.daysPerWeek();
        }

        int count = Math.clamp(profile.minutesPerSession()/10, 2, 6);
        var allowedDays = schedule.stream().map(s -> Map.of("week",s.week,"day",s.day,"focus",s.focus,
                "ids",s.candidates.stream().map(Entry::id).toList())).toList();
        var availableExercises = candidates.stream().map(e -> Map.of("id",e.id(),"name",e.name(),"target",e.target(),
                "bodyPart",e.bodyPart(),"equipment",e.equipment())).toList();
        var choices = model.ask("""
                Alege exercițiile pentru fiecare zi activă. Respectă profilul, echipamentul, obiectivul, durata și restricțiile.
                Pentru fiecare zi alege numai ID-uri distincte din lista admisă acelei zile, combinând grupe musculare.
                Returnează numai {"days":[{"week":1,"day":1,"ids":["..."]}]} cu fiecare zi activă.
                """, Map.of("profile",profile,"bmiCategory",category,"level",level,"count",count,"days",allowedDays,
                "exercises",availableExercises));
        List<Week> weeks = new ArrayList<>();
        String adaptedTitle = null;
        if (candidates.stream().allMatch(Focus.UPPER::accepts)) adaptedTitle = "Tren superior adaptat";
        if (candidates.stream().allMatch(Focus.LOWER::accepts)) adaptedTitle = "Tren inferior adaptat";
        for (int week = 1; week <= 2; week++) {
            List<Day> days = new ArrayList<>();
            for (int day = 1; day <= 7; day++) {
                Session session = null;
                for (Session active : schedule) if (active.week == week && active.day == day) session = active;
                if (session == null) days.add(new Day(day,"Odihnă",true,List.of()));
                else {
                    var exercises = choose(session, choices.path("days"), count).stream()
                            .map(e -> exercise(e, level, profile.goal())).toList();
                    String title = session.focus == Focus.FULL && adaptedTitle != null ? adaptedTitle : session.focus.title;
                    days.add(new Day(day,title,false,exercises));
                }
            }
            Style style = styles.get(week-1);
            weeks.add(new Week(week, style == Style.FULL_BODY && adaptedTitle != null ? adaptedTitle : style.title, days));
        }
        var result = new WorkoutPlanDto(UUID.randomUUID().toString(), Instant.now(), level, category, weeks);
        if (profiles.find(email).filter(profile::equals).isEmpty()) {
            throw new IllegalArgumentException("Profilul s-a modificat în timpul generării. Generează planul din nou.");
        }
        plans.save(new WorkoutPlanEntity(result.id(),email,result.createdAt(),profileHash(profile),json.writeValueAsString(result)));
        return result;
    }

    private String level(ProfileDto p, String category, JsonNode classification) {
        String ceiling = switch(p.activity()) {
            case "ACTIVE" -> "ADVANCED";
            case "MODERATE" -> "INTERMEDIATE";
            default -> "BEGINNER";
        };
        var levels = List.of("BEGINNER","INTERMEDIATE","ADVANCED");
        int proposed = levels.indexOf(classification.path("level").asString(""));
        if (!category.equals(classification.path("bmiCategory").asString(""))) proposed = -1;
        int cap = levels.indexOf(ceiling);
        if (!category.equals("Normoponderal") || !Objects.toString(p.limitations(),"").isBlank()) cap = Math.min(cap,1);
        return levels.get(proposed < 0 ? Math.min(cap,1) : Math.min(proposed,cap));
    }

    private List<Entry> choose(Session s, JsonNode suggestions, int count) {
        var byId = s.candidates.stream().collect(Collectors.toMap(Entry::id,e -> e));
        var chosen = new LinkedHashSet<Entry>();
        for (var suggestion : suggestions) {
            if (suggestion.path("week").asInt(-1) != s.week || suggestion.path("day").asInt(-1) != s.day) continue;
            for (var id : suggestion.path("ids")) {
                Entry exercise = byId.get(id.asString(""));
                if (exercise != null && chosen.size() < count) chosen.add(exercise);
            }
            break;
        }
        var rotation = new ArrayList<>(s.candidates);
        Collections.rotate(rotation, -(s.week+s.day-2));
        var targets = chosen.stream().map(Entry::target).collect(Collectors.toSet());
        for (Entry e : rotation) if (chosen.size() < count && targets.add(e.target())) chosen.add(e);
        for (Entry e : rotation) if (chosen.size() < count) chosen.add(e);
        return List.copyOf(chosen);
    }

    private Exercise exercise(Entry e, String level, String goal) {
        String media = "/api/workouts/media/" + e.id();
        boolean beginner = level.equals("BEGINNER");
        int reps = beginner ? 6 : goal.equals("ENDURANCE") ? 12 : 8;
        return new Exercise(e.id(), e.name(), e.bodyPart(), e.equipment(), e.target(), e.instructions(), e.instructionsRo(), media+"/image",
                media+"/gif", e.attribution(), beginner ? 1 : 2, reps, beginner ? 90 : 60);
    }

    private String profileHash(ProfileDto profile) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(json.writeValueAsBytes(profile)));
        } catch (NoSuchAlgorithmException e) { throw new AssertionError(e); }
    }

    @Override public Optional<WorkoutPlanDto> latest(String email) {
        return profiles.find(email).flatMap(p -> plans.findFirstByUserEmailAndProfileHashOrderByCreatedAtDescIdDesc(email,profileHash(p))
                .map(row -> json.readValue(row.getSnapshot(),WorkoutPlanDto.class)));
    }

    @Override public Optional<Path> media(String id, String kind) {
        var entry = catalog.entries().get(id);
        if (entry == null || !Set.of("image","gif").contains(kind)) return Optional.empty();
        return Optional.of(kind.equals("image") ? entry.image() : entry.gif()).filter(Files::isRegularFile);
    }
}

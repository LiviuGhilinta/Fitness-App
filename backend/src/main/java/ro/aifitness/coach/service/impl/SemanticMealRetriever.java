package ro.aifitness.coach.service.impl;

import java.time.Duration;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import ro.aifitness.coach.dto.FoodDto;

/** Ranks eligible recipes using local Ollama embeddings. Only public recipe vectors are cached. */
@Service
class SemanticMealRetriever {
    record Embeddings(List<double[]> embeddings) {}
    private final RestClient client;
    private final String model;
    private final Map<String,double[]> cache = new java.util.concurrent.ConcurrentHashMap<>();

    SemanticMealRetriever(@Value("${app.ollama-base-url}") String url,
                          @Value("${app.embedding-model:${app.ollama-model}}") String model) {
        this.model = model;
        var factory = new JdkClientHttpRequestFactory(java.net.http.HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(2)).build());
        factory.setReadTimeout(Duration.ofSeconds(35));
        client = RestClient.builder().baseUrl(url).requestFactory(factory).build();
    }

    Map<String,List<FoodDto>> rank(Map<String,List<FoodDto>> catalog, Map<String,String> preferences, String diet) {
        var slots = List.of("BREAKFAST", "LUNCH", "DINNER");
        var names = List.of("mic dejun", "prânz", "cină");
        var input = new ArrayList<String>();
        for (int i=0; i<slots.size(); i++)
            input.add(names.get(i) + ", preferință: " + preferences.getOrDefault(slots.get(i), "variat") + ", dietă: " + diet);
        var missing = catalog.values().stream().flatMap(List::stream).map(this::document)
                .distinct().filter(s -> !cache.containsKey(s)).toList();
        input.addAll(missing);
        try {
            var response = client.post().uri("/api/embed").body(Map.of("model",model,"input",input))
                    .retrieve().body(Embeddings.class);
            if (response == null || response.embeddings() == null || response.embeddings().size()!=input.size()) return catalog;
            var vectors = response.embeddings();
            for (double[] vector : vectors)
                if (vector == null || vector.length == 0 || vector.length != vectors.getFirst().length) return catalog;
            for (int i=0;i<missing.size();i++) cache.put(missing.get(i),vectors.get(slots.size()+i));
            var ranked = new LinkedHashMap<String,List<FoodDto>>();
            for (int i=0;i<slots.size();i++) {
                double[] query = vectors.get(i);
                ranked.put(slots.get(i),catalog.getOrDefault(slots.get(i),List.of()).stream()
                        .sorted(Comparator.comparingDouble((FoodDto f) -> similarity(query,cache.get(document(f)))).reversed())
                        .limit(10).toList());
            }
            return ranked;
        } catch (org.springframework.web.client.RestClientException unavailable) {
            return catalog;
        }
    }

    private String document(FoodDto food) { return food.name() + " (" + food.category() + ")"; }

    private double similarity(double[] a, double[] b) {
        double product=0, aa=0, bb=0;
        for (int i=0;i<a.length;i++) { product+=a[i]*b[i]; aa+=a[i]*a[i]; bb+=b[i]*b[i]; }
        return aa>0 && bb>0 ? product/Math.sqrt(aa*bb) : 0;
    }
}

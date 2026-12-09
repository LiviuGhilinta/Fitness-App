package ro.aifitness.coach.service.impl;

import ro.aifitness.coach.dto.FoodDto;
import ro.aifitness.coach.repository.FoodRepository;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

final class MealCatalog {
    private record Ingredient(String id, int grams) {}
    private record Recipe(String id, String slot, String group, String title, List<Ingredient> ingredients) {}
    private static final List<Recipe> RECIPES = readRecipes();

    private static List<Recipe> readRecipes() {
        var stream = Objects.requireNonNull(MealCatalog.class.getResourceAsStream("/meal-recipes.txt"));
        try (var reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            return reader.lines().map(line -> {
                String[] fields = line.split("\\|");
                List<Ingredient> ingredients = Arrays.stream(fields[4].split(" ")).map(part -> {
                    String[] pair = part.split(":");
                    return new Ingredient(pair[0], Integer.parseInt(pair[1]));
                }).toList();
                return new Recipe(fields[0], fields[1], fields[2], fields[3], ingredients);
            }).toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    static Map<String,List<FoodDto>> load(FoodRepository foods, String diet, String limitations) {
        List<String> ids = RECIPES.stream().flatMap(r -> r.ingredients.stream()).map(Ingredient::id).distinct().toList();
        Map<String,FoodDto> available = new HashMap<>();
        foods.findByIds(ids, diet, limitations).forEach(f -> available.put(f.foodId(), f));
        Map<String,List<FoodDto>> meals = new LinkedHashMap<>();
        for (Recipe recipe : RECIPES) {
            var slot = meals.computeIfAbsent(recipe.slot, key -> new ArrayList<>());
            if (!recipe.ingredients.stream().allMatch(i -> available.containsKey(i.id))) continue;
            int grams = 0;
            double kcal = 0, protein = 0, carbs = 0, fat = 0;
            for (Ingredient ingredient : recipe.ingredients) {
                FoodDto food = available.get(ingredient.id);
                grams += ingredient.grams;
                kcal += food.kcal() * ingredient.grams;
                protein += food.proteinG() * ingredient.grams;
                carbs += food.carbsG() * ingredient.grams;
                fat += food.fatG() * ingredient.grams;
            }
            slot.add(new FoodDto(recipe.id, recipe.title, recipe.group, kcal / grams, protein / grams, carbs / grams, fat / grams));
        }
        return meals;
    }

    // Visit every dish before reusing one. A filtered catalog may need extra distinct pairs.
    static List<List<FoodDto>> pairs(List<FoodDto> meals) {
        List<List<FoodDto>> pairs = new ArrayList<>();
        Set<String> used = new HashSet<>();
        for (int gap = 1; gap < meals.size(); gap++) {
            for (int parity = 0; parity < 2; parity++) {
                for (int i = parity; i < meals.size(); i += 2) {
                    int j = (i + gap) % meals.size();
                    if (used.add(Math.min(i,j) + "/" + Math.max(i,j))) {
                        pairs.add(List.of(meals.get(i), meals.get(j)));
                        if (pairs.size() == 10) return pairs;
                    }
                }
            }
        }
        throw new IllegalArgumentException("Prea puține preparate compatibile pentru zece perechi distincte.");
    }
}

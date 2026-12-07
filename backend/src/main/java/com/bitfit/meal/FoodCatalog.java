package com.bitfit.meal;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import com.bitfit.model.Food;
import com.bitfit.model.FoodItem;
import com.bitfit.model.Recipe;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * the two files that never change while the app runs, loaded once at startup:
 *   resources/foods.json     the foods catalog, macros per 100 g. rough usda values for now,
 *                            swap the file for a real usda import later (same fields)
 *   resources/recipes.json   the built-in recipes everyone gets. the file only lists foodId, amount
 *                            and unit for each ingredient, the macros get filled in here from the foods
 *
 * both recipe repositories get their built-ins from here, so built-ins never go in the database
 */
@Component
public class FoodCatalog {

    static final String FOOD_FILE = "/foods.json";
    static final String RECIPE_FILE = "/recipes.json";

    private final List<Food> foods;
    private final Map<String, Food> byId;
    private final List<Recipe> builtInRecipes;

    @Autowired
    public FoodCatalog() {
        this(load(FOOD_FILE, new TypeReference<List<Food>>() { }), load(RECIPE_FILE, new TypeReference<List<Recipe>>() { }));
    }

    // tests use this one to pass in their own foods and recipes
    FoodCatalog(List<Food> foods, List<Recipe> recipesFromFile) {
        this.foods = List.copyOf(foods);
        this.byId = this.foods.stream().collect(Collectors.toMap(Food::getFoodId, Function.identity()));
        this.builtInRecipes = fillIn(recipesFromFile);
    }

    public List<Food> allFoods() {
        return foods;
    }

    public Optional<Food> findFood(String foodId) {
        return Optional.ofNullable(foodId == null ? null : byId.get(foodId));
    }

    /** foods whose name has every word of the query, best matches first, at most limit */
    public List<Food> searchFoods(String query, int limit) {
        List<String> words = List.of(query.toLowerCase(Locale.ROOT).trim().split("\\s+"));
        // names that start with the search go first ("egg" before "egg white" before "chicken egg..."), then shorter names
        return foods.stream()
                .filter(food -> words.stream().allMatch(word -> lower(food).contains(word)))
                .sorted(Comparator.comparing((Food food) -> !lower(food).startsWith(words.get(0)))
                        .thenComparingInt(food -> food.getName().length()))
                .limit(limit)
                .toList();
    }

    public List<Recipe> builtInRecipes() {
        return builtInRecipes;
    }

    // works out each ingredient's macros from the foods, and makes sure nobody owns a built-in
    private List<Recipe> fillIn(List<Recipe> fromFile) {
        List<Recipe> filled = new ArrayList<>();
        for (Recipe recipe : fromFile) {
            List<FoodItem> ingredients = new ArrayList<>();
            for (FoodItem line : recipe.getIngredients()) {
                Food food = findFood(line.getFoodId())
                        .orElseThrow(() -> new IllegalStateException(recipe.getRecipeId() + " uses unknown food " + line.getFoodId()));
                ingredients.add(food.toFoodItem(line.getAmount(), line.getUnit()));
            }
            recipe.setIngredients(ingredients);
            recipe.setOwnerAccountId(null);
            filled.add(recipe);
        }
        return List.copyOf(filled);
    }

    private static String lower(Food food) {
        return food.getName() == null ? "" : food.getName().toLowerCase(Locale.ROOT);
    }

    private static <T> T load(String file, TypeReference<T> type) {
        try (InputStream in = FoodCatalog.class.getResourceAsStream(file)) {
            if (in == null) {
                throw new IllegalStateException("Missing " + file + " in src/main/resources");
            }
            return new ObjectMapper().readValue(in, type);
        } catch (IOException e) {
            throw new IllegalStateException("Couldn't read " + file, e);
        }
    }
}

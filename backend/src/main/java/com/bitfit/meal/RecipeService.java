package com.bitfit.meal;

import java.time.Clock;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import com.bitfit.model.Food;
import com.bitfit.model.FoodItem;
import com.bitfit.model.Nutrition;
import com.bitfit.model.Recipe;

/**
 * SERVICE layer: users building their own recipes out of foods from the catalog, and the food search
 * the recipe builder uses. every ingredient's macros come from the catalog, so the totals are always real numbers.
 *
 * who can see what: everyone sees the built-ins, only the owner sees (and can edit or delete) their own.
 * someone else's recipe acts like it doesn't exist (404), so ids can't be used to snoop
 */
@Service
public class RecipeService {

    /**
     * body for creating, editing or previewing a recipe:
     *   name         required, up to 60 characters
     *   mealType     breakfast, lunch, dinner or snack
     *   servings     how many people it feeds, 1-20 (default 1)
     *   minutes      optional, 0-1440
     *   ingredients  1-30 foods from the catalog, see IngredientRequest
     *   steps        optional, up to 30
     *   tags         optional, from Recipe.TAGS (vegan, gluten-free, ...)
     */
    public record RecipeRequest(String name, String mealType, Integer servings, Integer minutes,
                                List<IngredientRequest> ingredients, List<String> steps, List<String> tags) {
    }

    /** one ingredient line: which food, how much, and the unit ("g", "oz" or one of the food's portions) */
    public record IngredientRequest(String foodId, Double amount, String unit) {
    }

    /** what the api sends back for a recipe: the recipe plus its macros added up, since the Recipe doesn't store them */
    public record RecipeView(Recipe recipe, Nutrition perServing, Nutrition total) {

        public static RecipeView of(Recipe recipe) {
            return new RecipeView(recipe, recipe.calculateNutritionPerServing(), recipe.calculateTotalNutrition());
        }
    }

    static final int MIN_FOOD_SEARCH_LENGTH = 2;
    static final int MAX_NAME_LENGTH = 60;
    static final int MAX_SERVINGS = 20;
    static final int MAX_MINUTES = 1440;
    static final int MAX_INGREDIENTS = 30;
    static final int MAX_STEPS = 30;
    static final int MAX_STEP_LENGTH = 300;
    static final double MAX_GRAMS = 5000;   // per ingredient line, 5 kg is already a lot
    static final int MAX_RECIPES_PER_ACCOUNT = 100;

    private final RecipeRepository recipes;
    private final FoodCatalog foods;
    private final Clock clock;

    @Autowired
    public RecipeService(RecipeRepository recipes, FoodCatalog foods) {
        this(recipes, foods, Clock.systemDefaultZone());
    }

    RecipeService(RecipeRepository recipes, FoodCatalog foods, Clock clock) {
        this.recipes = recipes;
        this.foods = foods;
        this.clock = clock;
    }

    // searching "c" would match half the catalog, so short searches just come back empty
    public List<Food> searchFoods(String query, int limit) {
        String trimmed = query == null ? "" : query.trim();
        if (trimmed.length() < MIN_FOOD_SEARCH_LENGTH) {
            return List.of();
        }
        return foods.searchFoods(trimmed, limit);
    }

    public Food getFood(String foodId) {
        return foods.findFood(foodId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No food with id " + foodId));
    }

    /** built-ins, then the account's own */
    public List<Recipe> getVisibleRecipes(String accountId) {
        return recipes.findVisibleTo(accountId);
    }

    public List<Recipe> getMyRecipes(String accountId) {
        return recipes.findByOwner(accountId);
    }

    public Recipe getRecipe(String accountId, String recipeId) {
        return recipes.findById(recipeId)
                .filter(recipe -> canSee(accountId, recipe))
                .orElseThrow(() -> notFound(recipeId));
    }

    /** checks the recipe and adds up its macros without saving, for the builder's live totals */
    public Recipe preview(RecipeRequest request) {
        return validate(request);
    }

    public Recipe createRecipe(String accountId, RecipeRequest request) {
        Recipe recipe = validate(request);
        if (recipes.findByOwner(accountId).size() >= MAX_RECIPES_PER_ACCOUNT) {
            throw badRequest("You can have at most " + MAX_RECIPES_PER_ACCOUNT + " recipes, delete one first");
        }
        recipe.setRecipeId(UUID.randomUUID().toString());
        recipe.setOwnerAccountId(accountId);
        recipe.setUpdatedAt(clock.millis());
        return recipes.save(recipe);
    }

    /** replaces the whole recipe (name, ingredients, everything) */
    public Recipe updateRecipe(String accountId, String recipeId, RecipeRequest request) {
        ownRecipe(accountId, recipeId);
        Recipe recipe = validate(request);
        recipe.setRecipeId(recipeId);
        recipe.setOwnerAccountId(accountId);
        recipe.setUpdatedAt(clock.millis());
        return recipes.save(recipe);
    }

    public void deleteRecipe(String accountId, String recipeId) {
        ownRecipe(accountId, recipeId);
        recipes.delete(recipeId);
    }

    /**
     * checks the request and turns it into a Recipe (no id or owner yet), with each ingredient's
     * macros worked out from the catalog. reports every problem at once
     */
    Recipe validate(RecipeRequest request) {
        if (request == null) {
            throw badRequest("A recipe is required");
        }
        List<String> problems = new ArrayList<>();

        String name = request.name() == null ? "" : request.name().trim();
        if (name.isEmpty()) {
            problems.add("Recipe name is required");
        } else if (name.length() > MAX_NAME_LENGTH) {
            problems.add("Recipe name must be at most " + MAX_NAME_LENGTH + " characters");
        }

        String mealType = request.mealType() == null ? "" : request.mealType().trim().toLowerCase(Locale.ROOT);
        if (!Recipe.MEAL_TYPES.contains(mealType)) {
            problems.add("Meal type must be breakfast, lunch, dinner or snack");
        }

        int servings = request.servings() == null ? 1 : request.servings();
        if (servings < 1 || servings > MAX_SERVINGS) {
            problems.add("Servings must be 1-" + MAX_SERVINGS);
        }

        int minutes = request.minutes() == null ? 0 : request.minutes();
        if (minutes < 0 || minutes > MAX_MINUTES) {
            problems.add("Minutes must be 0-" + MAX_MINUTES);
        }

        List<FoodItem> ingredients = ingredients(request.ingredients(), problems);
        List<String> steps = steps(request.steps(), problems);
        List<String> tags = tags(request.tags(), problems);

        if (!problems.isEmpty()) {
            throw badRequest(String.join("; ", problems));
        }
        Recipe recipe = new Recipe(null, null, name, mealType, servings, ingredients, tags);
        recipe.setMinutes(minutes);
        recipe.setSteps(steps);
        return recipe;
    }

    private List<FoodItem> ingredients(List<IngredientRequest> lines, List<String> problems) {
        List<IngredientRequest> given = lines == null ? List.of() : lines;
        if (given.isEmpty()) {
            problems.add("Add at least one ingredient");
        } else if (given.size() > MAX_INGREDIENTS) {
            problems.add("A recipe can have at most " + MAX_INGREDIENTS + " ingredients");
            return List.of();
        }

        List<FoodItem> items = new ArrayList<>();
        for (int i = 0; i < given.size(); i++) {
            IngredientRequest line = given.get(i);
            String label = "Ingredient " + (i + 1);
            if (line == null) {
                problems.add(label + " is empty");
                continue;
            }
            Optional<Food> food = foods.findFood(line.foodId());
            if (food.isEmpty()) {
                problems.add(label + ": pick a food from the list");
                continue;
            }
            label = food.get().getName();
            Double amount = line.amount();
            if (amount == null || !(amount > 0) || amount.isInfinite()) {
                problems.add(label + ": amount must be more than 0");
                continue;
            }
            try {
                if (food.get().gramsFor(amount, line.unit()) > MAX_GRAMS) {
                    problems.add(label + ": that's more than " + (int) MAX_GRAMS + " g");
                    continue;
                }
                items.add(food.get().toFoodItem(amount, line.unit()));
            } catch (IllegalArgumentException e) {
                problems.add(e.getMessage());   // unit that food can't be measured in
            }
        }
        return items;
    }

    // trims steps and drops blank ones
    private static List<String> steps(List<String> given, List<String> problems) {
        List<String> steps = new ArrayList<>();
        for (String step : given == null ? List.<String>of() : given) {
            String trimmed = step == null ? "" : step.trim();
            if (trimmed.isEmpty()) {
                continue;
            }
            if (trimmed.length() > MAX_STEP_LENGTH) {
                problems.add("Step " + (steps.size() + 1) + " must be at most " + MAX_STEP_LENGTH + " characters");
            }
            steps.add(trimmed);
        }
        if (steps.size() > MAX_STEPS) {
            problems.add("A recipe can have at most " + MAX_STEPS + " steps");
        }
        return steps;
    }

    // "Gluten Free" -> "gluten-free", only tags from Recipe.TAGS, no repeats
    private static List<String> tags(List<String> given, List<String> problems) {
        Set<String> tags = new LinkedHashSet<>();
        for (String tag : given == null ? List.<String>of() : given) {
            if (tag == null || tag.isBlank()) {
                continue;
            }
            String cleaned = MealService.asTag(tag);
            if (Recipe.TAGS.contains(cleaned)) {
                tags.add(cleaned);
            } else {
                problems.add("Unknown tag '" + tag.trim() + "'");
            }
        }
        return new ArrayList<>(tags);
    }

    // the account's own recipe, for edit and delete
    private Recipe ownRecipe(String accountId, String recipeId) {
        Recipe recipe = getRecipe(accountId, recipeId);
        if (recipe.getOwnerAccountId() == null) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Built-in recipes can't be changed. Make your own copy instead");
        }
        return recipe;
    }

    private static boolean canSee(String accountId, Recipe recipe) {
        return recipe.getOwnerAccountId() == null || recipe.getOwnerAccountId().equals(accountId);
    }

    private static ResponseStatusException notFound(String recipeId) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "No recipe with id " + recipeId);
    }

    private static ResponseStatusException badRequest(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
}

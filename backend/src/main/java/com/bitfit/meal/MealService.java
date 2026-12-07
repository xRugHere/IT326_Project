package com.bitfit.meal;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import org.springframework.stereotype.Service;

import com.bitfit.meal.LlmClient.RecipePick;
import com.bitfit.meal.RecipeService.RecipeView;
import com.bitfit.model.Account;
import com.bitfit.model.FoodItem;
import com.bitfit.model.Recipe;

/**
 * SERVICE layer: picks recipes for a user, from the built-ins and their own recipes.
 *
 *   1. filter out anything they can't or won't eat (allergies, dislikes, diet, meal type, calories per serving).
 *      this is all done here in java, the llm never decides what's safe to eat
 *   2. sort what's left so the best matches are first, and keep the top SHORTLIST_SIZE
 *   3. let the llm pick from that shortlist
 *   4. double check its picks, and fill in from our own order if it fails or picks junk
 */
@Service
public class MealService {

    /**
     * body for POST /api/meals/suggestions. everything is optional:
     *   request      what they feel like, e.g. "high protein chicken"
     *   mealType     breakfast, lunch, dinner or snack (blank = any)
     *   count        how many to send back, 1-5 (default 3)
     *   maxCalories  per serving, 100-3000
     */
    public record SuggestMealsRequest(String request, String mealType, Integer count, Integer maxCalories) {
    }

    /** one suggested recipe (with its macros) and why it was picked (reason is null when the llm wasn't used) */
    public record MealSuggestion(RecipeView recipe, String reason) {
    }

    /** what comes back. pickedByAi is false when the llm failed or wasn't used, so the frontend can say "top matches" */
    public record MealSuggestions(List<MealSuggestion> suggestions, boolean pickedByAi) {
    }

    static final int SHORTLIST_SIZE = 20;

    private static final System.Logger LOG = System.getLogger(MealService.class.getName());

    // diet tags the recipes use. a restriction that's one of these means the recipe needs that tag
    static final Set<String> DIET_TAGS = Set.of("vegetarian", "vegan", "gluten-free", "dairy-free", "keto");

    // an allergy like "dairy" won't show up word for word in "greek yogurt", so these expand it.
    // anything not in here just gets matched as typed. add more once the real dataset is in
    static final Map<String, List<String>> ALLERGY_GROUPS = Map.of(
            "dairy", List.of("milk", "cheese", "yogurt", "butter", "cream", "parmesan", "whey"),
            "lactose", List.of("milk", "cheese", "yogurt", "butter", "cream", "parmesan", "whey"),
            "gluten", List.of("wheat", "pasta", "bread", "flour", "granola", "oats", "barley", "rye", "soy sauce"),
            "nuts", List.of("almond", "walnut", "cashew", "pecan", "pistachio", "hazelnut", "peanut"),
            "tree nuts", List.of("almond", "walnut", "cashew", "pecan", "pistachio", "hazelnut"),
            "peanuts", List.of("peanut"),
            "shellfish", List.of("shrimp", "crab", "lobster", "scallop"),
            "fish", List.of("salmon", "tuna", "cod", "tilapia"),
            "eggs", List.of("egg"),
            "soy", List.of("soy", "tofu", "edamame"));

    // words in the request that don't say anything about the food
    private static final Set<String> FILLER_WORDS = Set.of(
            "with", "and", "the", "for", "want", "something", "some", "like", "that", "food", "meal", "please");

    private final RecipeRepository recipes;
    private final LlmClient llm;

    public MealService(RecipeRepository recipes, LlmClient llm) {
        this.recipes = recipes;
        this.llm = llm;
    }

    /**
     * up to {@code count} recipes for the account. mealType and maxCalories can be null to skip them.
     * comes back empty (not an error) if nothing fits their preferences
     */
    public MealSuggestions suggestMeals(Account account, String userRequest, String mealType, Integer maxCalories, int count) {
        List<Recipe> shortlist = shortlist(account, userRequest, mealType, maxCalories);
        if (shortlist.isEmpty()) {
            return new MealSuggestions(List.of(), false);
        }

        List<RecipePick> picks;
        try {
            picks = llm.pickRecipes(userRequest, shortlist, count);
        } catch (RuntimeException e) {
            // no api key, the provider is down, bad json... just use our own order instead
            LOG.log(System.Logger.Level.WARNING, "LLM pick failed, using the shortlist order: " + e.getMessage());
            picks = List.of();
        }

        Map<String, Recipe> allowed = new LinkedHashMap<>();
        shortlist.forEach(recipe -> allowed.put(recipe.getRecipeId(), recipe));

        // only keep ids that are actually in the shortlist, so it can't sneak in something filtered out
        List<MealSuggestion> chosen = new ArrayList<>();
        for (RecipePick pick : picks == null ? List.<RecipePick>of() : picks) {
            if (chosen.size() == count) {
                break;
            }
            Recipe recipe = pick == null ? null : allowed.remove(pick.recipeId());
            if (recipe != null) {
                chosen.add(new MealSuggestion(RecipeView.of(recipe), pick.reason()));
            }
        }
        boolean pickedByAi = !chosen.isEmpty();

        // not enough good picks, top it up with the best of the rest
        for (Recipe recipe : allowed.values()) {
            if (chosen.size() == count) {
                break;
            }
            chosen.add(new MealSuggestion(RecipeView.of(recipe), null));
        }
        return new MealSuggestions(chosen, pickedByAi);
    }

    // TODO: addRecipeToPlan(accountId, recipeId) -> RecipeService.getRecipe(accountId, recipeId).toMeal(...) and add it to the
    //       WeeklyPlan's MealPlan. needs a small addMeal method in PlanService so this doesn't touch the plan repo directly

    /** steps 1 and 2: everything the user can eat, best matches first, at most SHORTLIST_SIZE */
    List<Recipe> shortlist(Account account, String userRequest, String mealType, Integer maxCalories) {
        List<String> avoid = foodsToAvoid(account);
        List<String> requiredTags = requiredDietTags(account);
        List<String> favorites = clean(account == null ? null : account.getFavoriteFoods());
        List<String> requestWords = requestWords(userRequest);
        String accountId = account == null ? null : account.getAccountId();

        return recipes.findVisibleTo(accountId).stream()
                .filter(recipe -> mealType == null || mealType.isBlank() || mealType.trim().equalsIgnoreCase(recipe.getMealType()))
                .filter(recipe -> maxCalories == null || recipe.calculateNutritionPerServing().calories() <= maxCalories)
                .filter(recipe -> avoid.stream().noneMatch(food -> mentions(recipe, food)))
                .filter(recipe -> tagsOf(recipe).containsAll(requiredTags))
                // sort is stable, so ties keep the order they have in recipes.json
                .sorted(Comparator.comparingInt((Recipe recipe) -> score(recipe, requestWords, favorites)).reversed())
                .limit(SHORTLIST_SIZE)
                .toList();
    }

    // allergies (expanded), dislikes, and restrictions that aren't diet tags, like "no pork" -> "pork"
    static List<String> foodsToAvoid(Account account) {
        if (account == null) {
            return List.of();
        }
        List<String> avoid = new ArrayList<>();
        for (String allergy : clean(account.getAllergies())) {
            avoid.addAll(ALLERGY_GROUPS.getOrDefault(allergy, List.of(allergy)));
        }
        avoid.addAll(clean(account.getDislikedFoods()));
        for (String restriction : clean(account.getDietaryRestrictions())) {
            if (!DIET_TAGS.contains(asTag(restriction))) {
                avoid.add(restriction.startsWith("no ") ? restriction.substring(3).trim() : restriction);
            }
        }
        return avoid;
    }

    static List<String> requiredDietTags(Account account) {
        if (account == null) {
            return List.of();
        }
        return clean(account.getDietaryRestrictions()).stream()
                .map(MealService::asTag)
                .filter(DIET_TAGS::contains)
                .toList();
    }

    // +1 for each word of the request the recipe mentions, +2 for each favorite food in it
    static int score(Recipe recipe, List<String> requestWords, List<String> favorites) {
        int score = 0;
        for (String word : requestWords) {
            if (mentions(recipe, word) || tagsOf(recipe).stream().anyMatch(tag -> tag.contains(word))) {
                score++;
            }
        }
        for (String favorite : favorites) {
            if (mentions(recipe, favorite)) {
                score += 2;
            }
        }
        return score;
    }

    // true if the name or any ingredient contains the food. plays it safe, so "egg" also hits "eggplant"
    static boolean mentions(Recipe recipe, String food) {
        if (food.isEmpty()) {
            return false;
        }
        if (recipe.getName() != null && recipe.getName().toLowerCase(Locale.ROOT).contains(food)) {
            return true;
        }
        return recipe.getIngredients().stream()
                .map(FoodItem::getName)
                .anyMatch(ingredient -> ingredient != null && ingredient.toLowerCase(Locale.ROOT).contains(food));
    }

    private static List<String> tagsOf(Recipe recipe) {
        return recipe.getTags().stream().filter(tag -> tag != null).map(MealService::asTag).toList();
    }

    // "Gluten Free" -> "gluten-free"
    static String asTag(String text) {
        return text.trim().toLowerCase(Locale.ROOT).replaceAll("[\\s_]+", "-");
    }

    static List<String> requestWords(String userRequest) {
        if (userRequest == null) {
            return List.of();
        }
        return List.of(userRequest.toLowerCase(Locale.ROOT).split("[^a-z]+")).stream()
                .filter(word -> word.length() >= 3 && !FILLER_WORDS.contains(word))
                .distinct()
                .toList();
    }

    // lowercase, trimmed, no blanks
    private static List<String> clean(List<String> items) {
        if (items == null) {
            return List.of();
        }
        return items.stream()
                .filter(item -> item != null && !item.isBlank())
                .map(item -> item.trim().toLowerCase(Locale.ROOT))
                .toList();
    }
}

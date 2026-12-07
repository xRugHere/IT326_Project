package com.bitfit.meal;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import com.bitfit.account.AccountService;
import com.bitfit.auth.AuthenticatedUser;
import com.bitfit.auth.TokenVerifier;
import com.bitfit.meal.MealPlanService.GenerateRequest;
import com.bitfit.meal.MealPlanService.MealPlanView;
import com.bitfit.meal.MealPlanService.PlanMealRequest;
import com.bitfit.meal.MealPlanService.ReplacePlanRequest;
import com.bitfit.meal.MealService.MealSuggestions;
import com.bitfit.meal.MealService.SuggestMealsRequest;
import com.bitfit.meal.RecipeService.RecipeRequest;
import com.bitfit.meal.RecipeService.RecipeView;
import com.bitfit.model.Account;
import com.bitfit.model.Food;
import com.bitfit.model.Recipe;

/**
 * HANDLER layer for foods, recipes, suggestions and the weekly meal plan: works out who's asking from their login token,
 * checks the simple stuff (limits, counts), and turns recipes into RecipeViews (recipe + added up macros).
 * same sign in check PlanHandler does: read "Authorization: Bearer <token>", verify it, load the account
 */
@Component
public class MealHandler {

    static final int DEFAULT_FOOD_LIMIT = 20;
    static final int MAX_FOOD_LIMIT = 50;
    static final int MAX_REQUEST_LENGTH = 200;
    static final int DEFAULT_COUNT = 3;
    static final int MAX_COUNT = 5;
    static final int MIN_CALORIES = 100;
    static final int MAX_CALORIES = 3000;

    private final RecipeService recipes;
    private final MealService meals;
    private final MealPlanService mealPlans;
    private final AccountService accountService;
    private final TokenVerifier tokenVerifier;

    public MealHandler(RecipeService recipes, MealService meals, MealPlanService mealPlans, AccountService accountService,
                       TokenVerifier tokenVerifier) {
        this.recipes = recipes;
        this.meals = meals;
        this.mealPlans = mealPlans;
        this.accountService = accountService;
        this.tokenVerifier = tokenVerifier;
    }

    // ---- foods ----

    public List<Food> searchFoods(String authorizationHeader, String query, Integer limit) {
        signedIn(authorizationHeader);
        int max = limit == null ? DEFAULT_FOOD_LIMIT : limit;
        if (max < 1 || max > MAX_FOOD_LIMIT) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Limit must be 1-" + MAX_FOOD_LIMIT);
        }
        return recipes.searchFoods(query, max);
    }

    public Food getFood(String authorizationHeader, String foodId) {
        signedIn(authorizationHeader);
        return recipes.getFood(foodId);
    }

    // ---- recipes ----

    public List<RecipeView> getRecipes(String authorizationHeader, boolean mineOnly) {
        String accountId = account(authorizationHeader).getAccountId();
        List<Recipe> found = mineOnly ? recipes.getMyRecipes(accountId) : recipes.getVisibleRecipes(accountId);
        return found.stream().map(RecipeView::of).toList();
    }

    public RecipeView getRecipe(String authorizationHeader, String recipeId) {
        return RecipeView.of(recipes.getRecipe(account(authorizationHeader).getAccountId(), recipeId));
    }

    public RecipeView preview(String authorizationHeader, RecipeRequest request) {
        signedIn(authorizationHeader);
        return RecipeView.of(recipes.preview(request));
    }

    public RecipeView createRecipe(String authorizationHeader, RecipeRequest request) {
        return RecipeView.of(recipes.createRecipe(account(authorizationHeader).getAccountId(), request));
    }

    public RecipeView updateRecipe(String authorizationHeader, String recipeId, RecipeRequest request) {
        return RecipeView.of(recipes.updateRecipe(account(authorizationHeader).getAccountId(), recipeId, request));
    }

    public void deleteRecipe(String authorizationHeader, String recipeId) {
        recipes.deleteRecipe(account(authorizationHeader).getAccountId(), recipeId);
    }

    // ---- suggestions ----

    public MealSuggestions suggestMeals(String authorizationHeader, SuggestMealsRequest request) {
        Account account = account(authorizationHeader);
        SuggestMealsRequest body = request == null ? new SuggestMealsRequest(null, null, null, null) : request;

        // check everything first so the user sees every problem at once
        List<String> problems = new ArrayList<>();
        String text = body.request() == null ? "" : body.request().trim();
        if (text.length() > MAX_REQUEST_LENGTH) {
            problems.add("Request must be at most " + MAX_REQUEST_LENGTH + " characters");
        }
        String mealType = body.mealType() == null || body.mealType().isBlank() ? null : body.mealType().trim().toLowerCase(Locale.ROOT);
        if (mealType != null && !Recipe.MEAL_TYPES.contains(mealType)) {
            problems.add("Meal type must be breakfast, lunch, dinner or snack");
        }
        int count = body.count() == null ? DEFAULT_COUNT : body.count();
        if (count < 1 || count > MAX_COUNT) {
            problems.add("Count must be 1-" + MAX_COUNT);
        }
        Integer maxCalories = body.maxCalories();
        if (maxCalories != null && (maxCalories < MIN_CALORIES || maxCalories > MAX_CALORIES)) {
            problems.add("Max calories must be " + MIN_CALORIES + "-" + MAX_CALORIES);
        }
        if (!problems.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, String.join("; ", problems));
        }

        return meals.suggestMeals(account, text, mealType, maxCalories, count);
    }

    // ---- weekly meal plan ----

    public MealPlanView getMealPlan(String authorizationHeader) {
        return mealPlans.getPlan(account(authorizationHeader));
    }

    public MealPlanView planMeal(String authorizationHeader, String day, String meal, PlanMealRequest request) {
        Account account = account(authorizationHeader);
        String checkedDay = checkDay(day);
        String checkedMeal = checkMeal(meal);
        if (request == null || request.recipeId() == null || request.recipeId().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Pick a recipe to add");
        }
        return mealPlans.planMeal(account, checkedDay, checkedMeal, request.recipeId().trim());
    }

    public MealPlanView clearMeal(String authorizationHeader, String day, String meal) {
        Account account = account(authorizationHeader);
        return mealPlans.clearMeal(account, checkDay(day), checkMeal(meal));
    }

    public MealPlanView replaceMealPlan(String authorizationHeader, ReplacePlanRequest request) {
        Account account = account(authorizationHeader);
        if (request == null || request.days() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Send the week's meals");
        }
        // day and meal names get tidied up here so the service only ever sees MONDAY / breakfast
        Map<String, Map<String, String>> days = new LinkedHashMap<>();
        request.days().forEach((day, dayMeals) -> {
            Map<String, String> checked = new LinkedHashMap<>();
            if (dayMeals != null) {
                dayMeals.forEach((meal, recipeId) -> checked.put(checkMeal(meal), recipeId));
            }
            days.put(checkDay(day), checked);
        });
        return mealPlans.replacePlan(account, days);
    }

    public MealPlanView generateMealPlan(String authorizationHeader, GenerateRequest request) {
        Account account = account(authorizationHeader);
        GenerateRequest body = request == null ? new GenerateRequest(null, null, null) : request;
        List<String> problems = new ArrayList<>();
        String text = body.request() == null ? "" : body.request().trim();
        if (text.length() > MAX_REQUEST_LENGTH) {
            problems.add("Request must be at most " + MAX_REQUEST_LENGTH + " characters");
        }
        Integer maxCalories = body.maxCalories();
        if (maxCalories != null && (maxCalories < MIN_CALORIES || maxCalories > MAX_CALORIES)) {
            problems.add("Max calories must be " + MIN_CALORIES + "-" + MAX_CALORIES);
        }
        if (!problems.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, String.join("; ", problems));
        }
        return mealPlans.generate(account, text, maxCalories, Boolean.TRUE.equals(body.includeSnacks()));
    }

    // "monday" -> "MONDAY"
    private static String checkDay(String day) {
        String upper = day == null ? "" : day.trim().toUpperCase(Locale.ROOT);
        if (!MealPlanService.DAYS.contains(upper)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Day must be MONDAY-SUNDAY");
        }
        return upper;
    }

    // "Lunch" -> "lunch"
    private static String checkMeal(String meal) {
        String lower = meal == null ? "" : meal.trim().toLowerCase(Locale.ROOT);
        if (!MealPlanService.MEALS.contains(lower)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Meal must be breakfast, lunch, dinner or snack");
        }
        return lower;
    }

    // ---- who's asking ----

    // just checks they're signed in, for things that don't need their account
    private AuthenticatedUser signedIn(String authorizationHeader) {
        if (authorizationHeader == null || !authorizationHeader.startsWith("Bearer ")) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Sign in first");
        }
        return tokenVerifier.verify(authorizationHeader.substring("Bearer ".length()).trim());
    }

    // the signed in user's account (for their food preferences and account id)
    private Account account(String authorizationHeader) {
        return accountService.getAccountByFirebaseUid(signedIn(authorizationHeader).uid());
    }
}

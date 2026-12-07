package com.bitfit.meal;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import com.bitfit.account.AccountService;
import com.bitfit.auth.AuthenticatedUser;
import com.bitfit.auth.TokenVerifier;
import com.bitfit.meal.MealService.MealSuggestions;
import com.bitfit.meal.MealService.SuggestMealsRequest;
import com.bitfit.meal.RecipeService.RecipeRequest;
import com.bitfit.meal.RecipeService.RecipeView;
import com.bitfit.model.Account;
import com.bitfit.model.Food;
import com.bitfit.model.Recipe;

/**
 * HANDLER layer for foods, recipes and suggestions: works out who's asking from their login token,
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
    private final AccountService accountService;
    private final TokenVerifier tokenVerifier;

    public MealHandler(RecipeService recipes, MealService meals, AccountService accountService, TokenVerifier tokenVerifier) {
        this.recipes = recipes;
        this.meals = meals;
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

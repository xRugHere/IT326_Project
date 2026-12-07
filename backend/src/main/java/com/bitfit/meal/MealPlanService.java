package com.bitfit.meal;

import java.time.Clock;
import java.time.DayOfWeek;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import com.bitfit.meal.MealService.MealSuggestion;
import com.bitfit.meal.MealService.MealSuggestions;
import com.bitfit.meal.RecipeService.RecipeView;
import com.bitfit.model.Account;
import com.bitfit.model.Recipe;
import com.bitfit.model.WeeklyMealPlan;

/**
 * SERVICE layer: someone's weekly meal plan. it repeats every week like the workout plan, each day
 * has a breakfast, lunch, dinner and snack. only recipe ids are saved, they get turned back into
 * recipes (with macros) when the plan is read, so a deleted recipe just shows as an empty slot.
 *
 * generating a plan reuses MealService for each meal, so the same allergy/diet filtering happens
 * in java first and the llm only ranks what's left. the week then goes round that list so the
 * same meal isn't on two days in a row (when there's more than one to pick from)
 */
@Service
public class MealPlanService {

    /** MONDAY-SUNDAY, same names the frontend and the workout plan use */
    public static final List<String> DAYS = Arrays.stream(DayOfWeek.values()).map(Enum::name).toList();

    /** in the order they show on a day */
    public static final List<String> MEALS = List.of("breakfast", "lunch", "dinner", "snack");

    // body for POST /api/meal-plan/generate. request is what they're going for this week,
    // maxCalories is per meal, includeSnacks adds a snack to every day
    public record GenerateRequest(String request, Integer maxCalories, Boolean includeSnacks) {
    }

    // body for PUT /api/meal-plan/{day}/{meal}
    public record PlanMealRequest(String recipeId) {
    }

    // body for PUT /api/meal-plan, the whole week at once: { "MONDAY": { "breakfast": "r001", ... }, ... }
    public record ReplacePlanRequest(Map<String, Map<String, String>> days) {
    }

    // one day: whatever's planned (meals that aren't planned are left out) and that day's totals, one serving each
    public record DayPlan(Map<String, RecipeView> meals, int calories, double protein, double carbs, double fat) {
    }

    // the whole week, every day MONDAY-SUNDAY is there even if it's empty.
    // pickedByAi only means something for a generated plan: false = the llm wasn't used or failed
    public record MealPlanView(Map<String, DayPlan> days, boolean pickedByAi) {
    }

    private final MealPlanRepository plans;
    private final RecipeService recipes;
    private final MealService meals;
    private final Clock clock;

    @Autowired
    public MealPlanService(MealPlanRepository plans, RecipeService recipes, MealService meals) {
        this(plans, recipes, meals, Clock.systemUTC());
    }

    MealPlanService(MealPlanRepository plans, RecipeService recipes, MealService meals, Clock clock) {
        this.plans = plans;
        this.recipes = recipes;
        this.meals = meals;
        this.clock = clock;
    }

    public MealPlanView getPlan(Account account) {
        return view(account, stored(account), false);
    }

    /** puts a recipe on one day's meal (replacing what was there). 404 if they can't see that recipe */
    public MealPlanView planMeal(Account account, String day, String meal, String recipeId) {
        recipes.getRecipe(account.getAccountId(), recipeId); // just checks it exists and they can see it
        WeeklyMealPlan plan = stored(account);
        plan.plan(day, meal, recipeId);
        return save(account, plan);
    }

    public MealPlanView clearMeal(Account account, String day, String meal) {
        WeeklyMealPlan plan = stored(account);
        plan.plan(day, meal, null);
        return save(account, plan);
    }

    /** swaps in a whole week, e.g. a generated plan they decided to keep. every recipe is checked first */
    public MealPlanView replacePlan(Account account, Map<String, Map<String, String>> days) {
        WeeklyMealPlan plan = new WeeklyMealPlan(account.getAccountId());
        days.forEach((day, dayMeals) -> dayMeals.forEach((meal, recipeId) -> {
            if (recipeId != null && !recipeId.isBlank()) {
                recipes.getRecipe(account.getAccountId(), recipeId);
                plan.plan(day, meal, recipeId);
            }
        }));
        return save(account, plan);
    }

    /** builds a new week from their preferences and what they asked for. NOT saved, they look at it first */
    public MealPlanView generate(Account account, String request, Integer maxCalories, boolean includeSnacks) {
        WeeklyMealPlan plan = new WeeklyMealPlan(account.getAccountId());
        boolean pickedByAi = false;
        for (String meal : MEALS) {
            if (meal.equals("snack") && !includeSnacks) {
                continue;
            }
            // best first. there are usually fewer recipes than days, so the week goes round the list
            MealSuggestions ranked = meals.suggestMeals(account, request, meal, maxCalories, DAYS.size());
            List<String> ids = ranked.suggestions().stream().map(MealSuggestion::recipe).map(v -> v.recipe().getRecipeId()).toList();
            pickedByAi |= ranked.pickedByAi();
            for (int i = 0; i < DAYS.size() && !ids.isEmpty(); i++) {
                plan.plan(DAYS.get(i), meal, ids.get(i % ids.size()));
            }
        }
        return view(account, plan, pickedByAi);
    }

    // ---- helpers

    private WeeklyMealPlan stored(Account account) {
        return plans.findByAccount(account.getAccountId()).orElseGet(() -> new WeeklyMealPlan(account.getAccountId()));
    }

    private MealPlanView save(Account account, WeeklyMealPlan plan) {
        plan.setUpdatedAt(clock.millis());
        plans.save(plan);
        return view(account, plan, false);
    }

    private MealPlanView view(Account account, WeeklyMealPlan plan, boolean pickedByAi) {
        Map<String, Optional<RecipeView>> found = new LinkedHashMap<>(); // each recipe looked up once
        Map<String, DayPlan> days = new LinkedHashMap<>();
        for (String day : DAYS) {
            Map<String, RecipeView> dayMeals = new LinkedHashMap<>();
            int calories = 0;
            double protein = 0, carbs = 0, fat = 0;
            for (String meal : MEALS) {
                String recipeId = plan.recipeFor(day, meal);
                if (recipeId == null) {
                    continue;
                }
                Optional<RecipeView> recipe = found.computeIfAbsent(recipeId, id -> visible(account, id));
                if (recipe.isPresent()) {
                    dayMeals.put(meal, recipe.get());
                    calories += recipe.get().perServing().calories();
                    protein += recipe.get().perServing().protein();
                    carbs += recipe.get().perServing().carbs();
                    fat += recipe.get().perServing().fat();
                }
            }
            days.put(day, new DayPlan(dayMeals, calories, round1(protein), round1(carbs), round1(fat)));
        }
        return new MealPlanView(days, pickedByAi);
    }

    // deleted or not theirs anymore -> empty
    private Optional<RecipeView> visible(Account account, String recipeId) {
        try {
            Recipe recipe = recipes.getRecipe(account.getAccountId(), recipeId);
            return Optional.of(RecipeView.of(recipe));
        } catch (ResponseStatusException e) {
            return Optional.empty();
        }
    }

    private static double round1(double value) {
        return Math.round(value * 10) / 10.0;
    }
}

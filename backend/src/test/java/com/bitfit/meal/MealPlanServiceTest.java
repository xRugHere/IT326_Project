package com.bitfit.meal;

import static com.bitfit.meal.TestKitchen.BEANS;
import static com.bitfit.meal.TestKitchen.CHICKEN;
import static com.bitfit.meal.TestKitchen.EGG;
import static com.bitfit.meal.TestKitchen.MILK;
import static com.bitfit.meal.TestKitchen.OATS;
import static com.bitfit.meal.TestKitchen.PARMESAN;
import static com.bitfit.meal.TestKitchen.PASTA;
import static com.bitfit.meal.TestKitchen.PEANUT_BUTTER;
import static com.bitfit.meal.TestKitchen.PORK;
import static com.bitfit.meal.TestKitchen.RICE;
import static com.bitfit.meal.TestKitchen.SALMON;
import static com.bitfit.meal.TestKitchen.SHRIMP;
import static com.bitfit.meal.TestKitchen.SPINACH;
import static com.bitfit.meal.TestKitchen.SWEET_POTATO;
import static com.bitfit.meal.TestKitchen.TORTILLA;
import static com.bitfit.meal.TestKitchen.recipe;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import com.bitfit.meal.LlmClient.RecipePick;
import com.bitfit.meal.MealPlanService.DayPlan;
import com.bitfit.meal.MealPlanService.MealPlanView;
import com.bitfit.meal.RecipeService.RecipeView;
import com.bitfit.model.Account;
import com.bitfit.model.Recipe;
import com.bitfit.model.WeeklyMealPlan;
import com.fasterxml.jackson.databind.ObjectMapper;

class MealPlanServiceTest {

    private static final List<Recipe> BUILT_IN = List.of(
            recipe("oats", "Peanut Oats", "breakfast", List.of("vegetarian"),
                    OATS.toFoodItem(1, "1/2 cup"), PEANUT_BUTTER.toFoodItem(1, "1 tbsp"), MILK.toFoodItem(1, "1 cup")),
            recipe("omelet", "Veggie Omelet", "breakfast", List.of("vegetarian", "gluten-free", "keto"),
                    EGG.toFoodItem(3, "1 large"), SPINACH.toFoodItem(1, "1 cup")),
            recipe("chicken", "Chicken Rice Bowl", "lunch", List.of("high-protein"),
                    CHICKEN.toFoodItem(150, "g"), RICE.toFoodItem(1, "1 cup")),
            // dinner calories per serving: tacos 397, salmon 466, pork 372, pasta 542
            recipe("tacos", "Bean Tacos", "dinner", List.of("vegan"), BEANS.toFoodItem(1, "1 cup"), TORTILLA.toFoodItem(3, "1 tortilla")),
            recipe("salmon", "Salmon Plate", "dinner", List.of(), SALMON.toFoodItem(1, "1 fillet"), SWEET_POTATO.toFoodItem(130, "g")),
            recipe("pork", "Pork Chops", "dinner", List.of(), PORK.toFoodItem(200, "g"), SWEET_POTATO.toFoodItem(100, "g")),
            recipe("pasta", "Shrimp Pasta", "dinner", List.of(),
                    PASTA.toFoodItem(100, "g"), SHRIMP.toFoodItem(150, "g"), PARMESAN.toFoodItem(2, "1 tbsp")),
            recipe("pbmilk", "PB Milk", "snack", List.of(), MILK.toFoodItem(1, "1 cup"), PEANUT_BUTTER.toFoodItem(1, "1 tbsp")));

    // stand in for the llm: takes the shortlist in order, which is already sorted by best match
    private static final LlmClient FIRST_FEW = (request, shortlist, count) -> shortlist.stream()
            .limit(count).map(recipe -> new RecipePick(recipe.getRecipeId(), null)).toList();
    private static final LlmClient BROKEN = (request, shortlist, count) -> {
        throw new IllegalStateException("no api key");
    };

    private final InMemoryRecipeRepository recipeRepository = new InMemoryRecipeRepository(BUILT_IN);
    private final RecipeService recipes = new RecipeService(recipeRepository, TestKitchen.foods());
    private final CopyingPlans plans = new CopyingPlans();
    private final Account me = account("acct-me");

    private MealPlanService service(LlmClient llm) {
        return new MealPlanService(plans, recipes, new MealService(recipeRepository, llm));
    }

    private final MealPlanService service = service(FIRST_FEW);

    @Test
    void emptyPlanStillHasEveryDay() {
        MealPlanView plan = service.getPlan(me);
        assertEquals(MealPlanService.DAYS, List.copyOf(plan.days().keySet()));
        assertTrue(plan.days().values().stream().allMatch(day -> day.meals().isEmpty() && day.calories() == 0));
        assertEquals("MONDAY", MealPlanService.DAYS.get(0));
        assertEquals("SUNDAY", MealPlanService.DAYS.get(6));
    }

    @Test
    void planningAMealSavesItWithTheDaysTotals() {
        service.planMeal(me, "MONDAY", "breakfast", "omelet");
        service.planMeal(me, "MONDAY", "dinner", "pork");

        DayPlan monday = service.getPlan(me).days().get("MONDAY"); // read back from what was saved
        assertEquals(List.of("breakfast", "dinner"), List.copyOf(monday.meals().keySet()));
        int expected = calories("omelet") + calories("pork");
        assertEquals(expected, monday.calories());
        assertTrue(monday.protein() > 0);
        assertTrue(service.getPlan(me).days().get("TUESDAY").meals().isEmpty());
    }

    @Test
    void planningAgainReplacesAndClearingRemoves() {
        service.planMeal(me, "FRIDAY", "dinner", "pork");
        service.planMeal(me, "FRIDAY", "dinner", "tacos");
        assertEquals("tacos", recipeOn(service.getPlan(me), "FRIDAY", "dinner"));

        service.clearMeal(me, "FRIDAY", "dinner");
        assertNull(recipeOn(service.getPlan(me), "FRIDAY", "dinner"));
        assertTrue(plans.findByAccount(me.getAccountId()).orElseThrow().getDays().isEmpty()); // empty days get dropped
    }

    @Test
    void cantPlanARecipeYouCantSee() {
        recipeRepository.save(new Recipe("theirs", "acct-other", "Their Bowl", "lunch", 1, List.of(CHICKEN.toFoodItem(100, "g")), List.of()));
        assertStatus(HttpStatus.NOT_FOUND, () -> service.planMeal(me, "MONDAY", "lunch", "theirs"));
        assertStatus(HttpStatus.NOT_FOUND, () -> service.planMeal(me, "MONDAY", "lunch", "made-up"));
        assertTrue(plans.findByAccount(me.getAccountId()).isEmpty());
    }

    @Test
    void deletedRecipesJustShowAsEmpty() {
        recipeRepository.save(new Recipe("mine", me.getAccountId(), "My Bowl", "lunch", 1, List.of(CHICKEN.toFoodItem(100, "g")), List.of()));
        service.planMeal(me, "MONDAY", "lunch", "mine");
        recipeRepository.delete("mine");

        DayPlan monday = service.getPlan(me).days().get("MONDAY");
        assertTrue(monday.meals().isEmpty());
        assertEquals(0, monday.calories());
    }

    @Test
    void generatingFillsTheWeekWithoutSavingIt() {
        MealPlanView plan = service.generate(me, "", null, false);

        assertTrue(plan.pickedByAi());
        for (String day : MealPlanService.DAYS) {
            DayPlan meals = plan.days().get(day);
            assertEquals(List.of("breakfast", "lunch", "dinner"), List.copyOf(meals.meals().keySet()), day);
            assertTrue(meals.calories() > 0);
        }
        assertTrue(plans.findByAccount(me.getAccountId()).isEmpty()); // they look at it first
    }

    @Test
    void generatedWeekGoesRoundSoMealsDontRepeatBackToBack() {
        MealPlanView plan = service.generate(me, "", null, false);
        List<String> breakfasts = new ArrayList<>(), dinners = new ArrayList<>();
        for (String day : MealPlanService.DAYS) {
            breakfasts.add(recipeOn(plan, day, "breakfast"));
            dinners.add(recipeOn(plan, day, "dinner"));
        }
        for (int i = 1; i < 7; i++) {
            assertNotEquals(breakfasts.get(i - 1), breakfasts.get(i));
            assertNotEquals(dinners.get(i - 1), dinners.get(i));
        }
        assertEquals(4, dinners.stream().distinct().count()); // every dinner gets used
        assertTrue(MealPlanService.DAYS.stream().allMatch(day -> "chicken".equals(recipeOn(plan, day, "lunch")))); // only one lunch
    }

    @Test
    void snacksOnlyWhenAskedFor() {
        assertNull(recipeOn(service.generate(me, "", null, false), "MONDAY", "snack"));
        assertEquals("pbmilk", recipeOn(service.generate(me, "", null, true), "MONDAY", "snack"));
    }

    @Test
    void generatingRespectsAllergiesAndTheCalorieCap() {
        me.setAllergies(List.of("shellfish"));
        MealPlanView noShrimp = service.generate(me, "", null, false);
        assertFalse(MealPlanService.DAYS.stream().anyMatch(day -> "pasta".equals(recipeOn(noShrimp, day, "dinner"))));

        MealPlanView light = service.generate(me, "", 400, false);
        for (String day : MealPlanService.DAYS) {
            String dinner = recipeOn(light, day, "dinner");
            assertTrue(dinner.equals("pork") || dinner.equals("tacos"), dinner);
        }
    }

    @Test
    void generatingStillWorksWhenTheLlmIsDown() {
        MealPlanView plan = service(BROKEN).generate(me, "high protein", null, false);
        assertFalse(plan.pickedByAi());
        assertEquals("chicken", recipeOn(plan, "WEDNESDAY", "lunch"));
    }

    @Test
    void keepingAGeneratedPlanSavesTheWholeWeek() {
        service.planMeal(me, "SUNDAY", "snack", "pbmilk"); // gets replaced

        service.replacePlan(me, Map.of("MONDAY", Map.of("breakfast", "oats", "dinner", "salmon"), "TUESDAY", Map.of("lunch", "chicken")));

        MealPlanView saved = service.getPlan(me);
        assertEquals("oats", recipeOn(saved, "MONDAY", "breakfast"));
        assertEquals("salmon", recipeOn(saved, "MONDAY", "dinner"));
        assertEquals("chicken", recipeOn(saved, "TUESDAY", "lunch"));
        assertNull(recipeOn(saved, "SUNDAY", "snack"));
    }

    @Test
    void replacingWithABadRecipeSavesNothing() {
        service.planMeal(me, "SUNDAY", "snack", "pbmilk");
        assertStatus(HttpStatus.NOT_FOUND, () -> service.replacePlan(me, Map.of("MONDAY", Map.of("breakfast", "made-up"))));
        assertEquals("pbmilk", recipeOn(service.getPlan(me), "SUNDAY", "snack"));
    }

    // ---- helpers

    private int calories(String recipeId) {
        return RecipeView.of(recipeRepository.findById(recipeId).orElseThrow()).perServing().calories();
    }

    private static String recipeOn(MealPlanView plan, String day, String meal) {
        RecipeView view = plan.days().get(day).meals().get(meal);
        return view == null ? null : view.recipe().getRecipeId();
    }

    private static Account account(String id) {
        Account account = new Account();
        account.setAccountId(id);
        return account;
    }

    private static void assertStatus(HttpStatus expected, org.junit.jupiter.api.function.Executable code) {
        ResponseStatusException e = assertThrows(ResponseStatusException.class, code);
        assertEquals(expected, e.getStatusCode());
    }

    // copies like firestore does, so a change only sticks if it's saved
    static class CopyingPlans implements MealPlanRepository {
        private final MealPlanRepository stored = new MealPlanRepository.InMemory();
        private final ObjectMapper json = new ObjectMapper();

        private WeeklyMealPlan copy(WeeklyMealPlan plan) {
            try {
                return json.readValue(json.writeValueAsString(plan), WeeklyMealPlan.class);
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
        }

        @Override public Optional<WeeklyMealPlan> findByAccount(String id) { return stored.findByAccount(id).map(this::copy); }
        @Override public WeeklyMealPlan save(WeeklyMealPlan plan) { stored.save(copy(plan)); return plan; }
    }
}

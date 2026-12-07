package com.bitfit.meal;

import static com.bitfit.meal.TestKitchen.BEANS;
import static com.bitfit.meal.TestKitchen.BROCCOLI;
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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.bitfit.meal.LlmClient.RecipePick;
import com.bitfit.meal.MealService.MealSuggestion;
import com.bitfit.meal.MealService.MealSuggestions;
import com.bitfit.model.Account;
import com.bitfit.model.Recipe;

public class MealServiceTest {

    // run without maven: compile with junit on the classpath and run this class
    public static void main(String[] args) {
        // a fresh object for each test, so recipes saved in one don't leak into the next
        new MealServiceTest().noPreferencesKeepsFileOrder();
        new MealServiceTest().allergyIsNeverSuggested();
        new MealServiceTest().allergyGroupCatchesIngredientNames();
        new MealServiceTest().dislikedFoodsAreSkipped();
        new MealServiceTest().dietRestrictionNeedsTheTag();
        new MealServiceTest().restrictionThatIsntATagIsAvoided();
        new MealServiceTest().mealTypeAndCaloriesPerServingFilter();
        new MealServiceTest().requestWordsRankFirst();
        new MealServiceTest().favoriteFoodsRankFirst();
        new MealServiceTest().myOwnRecipesAreSuggestedButNotOtherPeoples();
        new MealServiceTest().suggestionsComeWithTheirMacros();
        new MealServiceTest().llmPicksAreUsedInItsOrderWithReasons();
        new MealServiceTest().llmCantPickFilteredOrMadeUpRecipes();
        new MealServiceTest().llmFailureFallsBackToOurOrder();
        new MealServiceTest().nothingFitsReturnsEmptyWithoutAskingTheLlm();
        System.out.println("All MealService tests passed.");
    }

    // dinner calories per serving: tacos 397, salmon 466, pork 372, pasta 542
    private static final List<Recipe> BUILT_IN = List.of(
            recipe("oats", "Peanut Oats", "breakfast", List.of("vegetarian"),
                    OATS.toFoodItem(1, "1/2 cup"), PEANUT_BUTTER.toFoodItem(1, "1 tbsp"), MILK.toFoodItem(1, "1 cup")),
            recipe("omelet", "Veggie Omelet", "breakfast", List.of("vegetarian", "gluten-free", "keto"),
                    EGG.toFoodItem(3, "1 large"), SPINACH.toFoodItem(1, "1 cup")),
            recipe("chicken", "Chicken Rice Bowl", "lunch", List.of("high-protein", "dairy-free", "gluten-free"),
                    CHICKEN.toFoodItem(150, "g"), RICE.toFoodItem(1, "1 cup"), BROCCOLI.toFoodItem(90, "g")),
            recipe("tacos", "Bean Tacos", "dinner", List.of("vegan", "vegetarian", "gluten-free", "dairy-free"),
                    BEANS.toFoodItem(1, "1 cup"), TORTILLA.toFoodItem(3, "1 tortilla")),
            recipe("salmon", "Salmon Plate", "dinner", List.of("gluten-free", "dairy-free", "high-protein"),
                    SALMON.toFoodItem(1, "1 fillet"), SWEET_POTATO.toFoodItem(130, "g")),
            recipe("pork", "Pork Chops", "dinner", List.of("gluten-free", "dairy-free", "high-protein"),
                    PORK.toFoodItem(200, "g"), SWEET_POTATO.toFoodItem(100, "g")),
            recipe("pasta", "Shrimp Pasta", "dinner", List.of("high-protein"),
                    PASTA.toFoodItem(100, "g"), SHRIMP.toFoodItem(150, "g"), PARMESAN.toFoodItem(2, "1 tbsp")));

    private final InMemoryRecipeRepository repository = new InMemoryRecipeRepository(BUILT_IN);

    // stand in for the llm: just takes the first few of the shortlist, which is already sorted by best match
    private static final LlmClient FIRST_FEW = (request, shortlist, count) -> shortlist.stream()
            .limit(count).map(recipe -> new RecipePick(recipe.getRecipeId(), null)).toList();

    private MealService serviceWith(LlmClient llm) {
        return new MealService(repository, llm);
    }

    private static Account account() {
        Account account = new Account();
        account.setAccountId("acct-1");
        return account;
    }

    private static List<String> ids(MealSuggestions result) {
        return result.suggestions().stream().map(s -> s.recipe().recipe().getRecipeId()).toList();
    }

    @Test
    void noPreferencesKeepsFileOrder() {
        MealSuggestions result = serviceWith(FIRST_FEW).suggestMeals(account(), "", null, null, 3);

        assertEquals(List.of("oats", "omelet", "chicken"), ids(result));
    }

    @Test
    void allergyIsNeverSuggested() {
        Account account = account();
        account.setAllergies(List.of("Peanuts"));

        MealSuggestions result = serviceWith(FIRST_FEW).suggestMeals(account, "", null, null, 5);

        assertFalse(ids(result).contains("oats"));
        assertEquals(5, result.suggestions().size());
    }

    @Test
    void allergyGroupCatchesIngredientNames() {
        Account account = account();
        account.setAllergies(List.of("dairy"));   // milk in the oats, parmesan in the pasta

        List<String> ids = ids(serviceWith(FIRST_FEW).suggestMeals(account, "", null, null, 5));

        assertFalse(ids.contains("oats"));
        assertFalse(ids.contains("pasta"));
    }

    @Test
    void dislikedFoodsAreSkipped() {
        Account account = account();
        account.setDislikedFoods(List.of("salmon"));

        List<String> ids = ids(serviceWith(FIRST_FEW).suggestMeals(account, "", "dinner", null, 5));

        assertEquals(List.of("tacos", "pork", "pasta"), ids);
    }

    @Test
    void dietRestrictionNeedsTheTag() {
        Account account = account();
        account.setDietaryRestrictions(List.of("Vegan"));

        assertEquals(List.of("tacos"), ids(serviceWith(FIRST_FEW).suggestMeals(account, "", null, null, 5)));
    }

    @Test
    void restrictionThatIsntATagIsAvoided() {
        Account account = account();
        account.setDietaryRestrictions(List.of("no pork"));

        List<String> ids = ids(serviceWith(FIRST_FEW).suggestMeals(account, "", "dinner", null, 5));

        assertEquals(List.of("tacos", "salmon", "pasta"), ids);
    }

    @Test
    void mealTypeAndCaloriesPerServingFilter() {
        MealSuggestions result = serviceWith(FIRST_FEW).suggestMeals(account(), "", "Dinner", 400, 5);

        assertEquals(List.of("tacos", "pork"), ids(result));
    }

    @Test
    void requestWordsRankFirst() {
        MealSuggestions result = serviceWith(FIRST_FEW).suggestMeals(account(), "something with salmon", "dinner", null, 2);

        assertEquals("salmon", ids(result).get(0));
    }

    @Test
    void favoriteFoodsRankFirst() {
        Account account = account();
        account.setFavoriteFoods(List.of("Shrimp"));

        assertEquals("pasta", ids(serviceWith(FIRST_FEW).suggestMeals(account, "", null, null, 3)).get(0));
    }

    @Test
    void myOwnRecipesAreSuggestedButNotOtherPeoples() {
        Recipe mine = new Recipe("mine", "acct-1", "My Egg Toast", "breakfast", 1, List.of(EGG.toFoodItem(2, "1 large")), List.of());
        Recipe theirs = new Recipe("theirs", "acct-2", "Their Oats", "breakfast", 1, List.of(OATS.toFoodItem(1, "1/2 cup")), List.of());
        repository.save(mine);
        repository.save(theirs);

        List<String> ids = ids(serviceWith(FIRST_FEW).suggestMeals(account(), "", "breakfast", null, 5));

        assertEquals(List.of("oats", "omelet", "mine"), ids);
    }

    @Test
    void suggestionsComeWithTheirMacros() {
        MealSuggestion tacos = serviceWith(FIRST_FEW).suggestMeals(account(), "", "dinner", null, 1).suggestions().get(0);

        assertEquals(397, tacos.recipe().perServing().calories());
        assertEquals(397, tacos.recipe().total().calories());
    }

    @Test
    void llmPicksAreUsedInItsOrderWithReasons() {
        LlmClient llm = (request, shortlist, count) -> List.of(
                new RecipePick("salmon", "lots of protein"),
                new RecipePick("tacos", "quick and filling"));

        MealSuggestions result = serviceWith(llm).suggestMeals(account(), "dinner idea", "dinner", null, 2);

        assertEquals(List.of("salmon", "tacos"), ids(result));
        assertEquals("lots of protein", result.suggestions().get(0).reason());
        assertTrue(result.pickedByAi());
    }

    @Test
    void llmCantPickFilteredOrMadeUpRecipes() {
        Account account = account();
        account.setAllergies(List.of("shellfish"));
        // pasta has shrimp so it was filtered out, and "r999" doesn't exist
        LlmClient llm = (request, shortlist, count) -> List.of(
                new RecipePick("pasta", null),
                new RecipePick("r999", null),
                new RecipePick("salmon", null),
                new RecipePick("salmon", null));

        MealSuggestions result = serviceWith(llm).suggestMeals(account, "", null, null, 2);

        // salmon from the llm, then topped up with the first recipe left over
        assertEquals(List.of("salmon", "oats"), ids(result));
        assertTrue(result.pickedByAi());
    }

    @Test
    void llmFailureFallsBackToOurOrder() {
        LlmClient broken = (request, shortlist, count) -> {
            throw new IllegalStateException("the llm is down");
        };

        MealSuggestions result = serviceWith(broken).suggestMeals(account(), "", null, null, 3);

        assertEquals(List.of("oats", "omelet", "chicken"), ids(result));
        assertFalse(result.pickedByAi());
        assertNull(result.suggestions().get(0).reason());
    }

    @Test
    void nothingFitsReturnsEmptyWithoutAskingTheLlm() {
        Account account = account();
        account.setDietaryRestrictions(List.of("vegan"));
        account.setAllergies(List.of("beans"));
        boolean[] asked = { false };
        LlmClient llm = (request, shortlist, count) -> {
            asked[0] = true;
            return List.of();
        };

        MealSuggestions result = serviceWith(llm).suggestMeals(account, "", null, null, 3);

        assertTrue(result.suggestions().isEmpty());
        assertFalse(asked[0]);
    }
}

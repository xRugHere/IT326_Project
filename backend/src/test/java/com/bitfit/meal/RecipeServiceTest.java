package com.bitfit.meal;

import static com.bitfit.meal.TestKitchen.BEANS;
import static com.bitfit.meal.TestKitchen.TORTILLA;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import com.bitfit.meal.RecipeService.IngredientRequest;
import com.bitfit.meal.RecipeService.RecipeRequest;
import com.bitfit.model.Recipe;

public class RecipeServiceTest {

    // run without maven: compile with junit on the classpath and run this class
    public static void main(String[] args) {
        // a fresh object for each test, so recipes saved in one don't leak into the next
        new RecipeServiceTest().createWorksOutMacrosFromTheFoods();
        new RecipeServiceTest().portionUnitsIgnoreCase();
        new RecipeServiceTest().everyProblemIsReportedAtOnce();
        new RecipeServiceTest().needsAtLeastOneIngredient();
        new RecipeServiceTest().tooMuchOfOneIngredientIsRejected();
        new RecipeServiceTest().blankStepsAreDroppedAndTagsAreCleaned();
        new RecipeServiceTest().previewDoesNotSave();
        new RecipeServiceTest().othersCantSeeOrChangeMyRecipe();
        new RecipeServiceTest().foodSearchSkipsShortSearchesAndUnknownFoodsAre404();
        new RecipeServiceTest().builtInsAreVisibleButReadOnly();
        new RecipeServiceTest().visibleListIsBuiltInsThenMine();
        new RecipeServiceTest().updateReplacesTheRecipeAndKeepsItsId();
        new RecipeServiceTest().deleteRemovesIt();
        new RecipeServiceTest().recipeLimitPerAccount();
        System.out.println("All RecipeService tests passed.");
    }

    private static final long NOW = Instant.parse("2026-12-06T12:00:00Z").toEpochMilli();

    private final InMemoryRecipeRepository repository = new InMemoryRecipeRepository(List.of(
            TestKitchen.recipe("tacos", "Bean Tacos", "dinner", List.of("vegan"),
                    BEANS.toFoodItem(1, "1 cup"), TORTILLA.toFoodItem(3, "1 tortilla"))));

    private final RecipeService service = new RecipeService(repository, TestKitchen.foods(),
            Clock.fixed(Instant.ofEpochMilli(NOW), ZoneOffset.UTC));

    // 300 g chicken (360 cal) + 2 cups rice (411 cal), 2 servings
    private static RecipeRequest chickenBowl(String name) {
        return new RecipeRequest(name, "Lunch", 2, 25,
                List.of(new IngredientRequest("chicken-breast", 300.0, "g"), new IngredientRequest("white-rice", 2.0, "1 cup")),
                List.of("Cook the chicken.", "Serve over rice."), List.of("High Protein"));
    }

    private static void assertStatus(HttpStatus status, Runnable call) {
        ResponseStatusException e = assertThrows(ResponseStatusException.class, call::run);
        assertEquals(status, e.getStatusCode());
    }

    @Test
    void createWorksOutMacrosFromTheFoods() {
        Recipe recipe = service.createRecipe("acct-1", chickenBowl("  Chicken Bowl "));

        assertNotNull(recipe.getRecipeId());
        assertEquals("acct-1", recipe.getOwnerAccountId());
        assertEquals("Chicken Bowl", recipe.getName());
        assertEquals("lunch", recipe.getMealType());
        assertEquals(List.of("high-protein"), recipe.getTags());
        assertEquals(NOW, recipe.getUpdatedAt());
        assertEquals(771, recipe.calculateTotalNutrition().calories());
        assertEquals(386, recipe.calculateNutritionPerServing().calories());
        assertEquals(76.0, recipe.calculateTotalNutrition().protein());   // 67.5 chicken + 8.5 rice
        assertEquals(38.0, recipe.calculateNutritionPerServing().protein());
        assertEquals("chicken-breast", recipe.getIngredients().get(0).getFoodId());
        assertTrue(repository.findById(recipe.getRecipeId()).isPresent());
    }

    @Test
    void portionUnitsIgnoreCase() {
        RecipeRequest request = new RecipeRequest("Rice", "lunch", 1, null,
                List.of(new IngredientRequest("white-rice", 1.0, "1 CUP")), null, null);

        Recipe recipe = service.createRecipe("acct-1", request);

        assertEquals("1 cup", recipe.getIngredients().get(0).getUnit());
        assertEquals(205, recipe.calculateTotalNutrition().calories());
    }

    @Test
    void everyProblemIsReportedAtOnce() {
        RecipeRequest bad = new RecipeRequest(" ", "brunch", 0, -5,
                List.of(new IngredientRequest("unicorn", 1.0, "g"),
                        new IngredientRequest("chicken-breast", 0.0, "g"),
                        new IngredientRequest("white-rice", 1.0, "cups")),
                null, List.of("spicy"));

        ResponseStatusException e = assertThrows(ResponseStatusException.class, () -> service.createRecipe("acct-1", bad));

        String message = e.getMessage();
        assertEquals(HttpStatus.BAD_REQUEST, e.getStatusCode());
        assertTrue(message.contains("Recipe name is required"), message);
        assertTrue(message.contains("Meal type must be"), message);
        assertTrue(message.contains("Servings must be"), message);
        assertTrue(message.contains("Minutes must be"), message);
        assertTrue(message.contains("Ingredient 1: pick a food"), message);
        assertTrue(message.contains("Chicken breast, raw: amount must be more than 0"), message);
        assertTrue(message.contains("can't be measured in 'cups'"), message);
        assertTrue(message.contains("Unknown tag 'spicy'"), message);
        assertTrue(repository.findByOwner("acct-1").isEmpty());
    }

    @Test
    void needsAtLeastOneIngredient() {
        RecipeRequest empty = new RecipeRequest("Air", "snack", 1, null, List.of(), null, null);

        ResponseStatusException e = assertThrows(ResponseStatusException.class, () -> service.createRecipe("acct-1", empty));

        assertTrue(e.getMessage().contains("Add at least one ingredient"));
    }

    @Test
    void tooMuchOfOneIngredientIsRejected() {
        RecipeRequest huge = new RecipeRequest("Bulk", "dinner", 1, null,
                List.of(new IngredientRequest("chicken-breast", 6000.0, "g")), null, null);

        ResponseStatusException e = assertThrows(ResponseStatusException.class, () -> service.createRecipe("acct-1", huge));

        assertTrue(e.getMessage().contains("more than 5000 g"));
    }

    @Test
    void blankStepsAreDroppedAndTagsAreCleaned() {
        RecipeRequest request = new RecipeRequest("Beans", "dinner", 1, null,
                List.of(new IngredientRequest("black-beans", 1.0, "1 cup")),
                Arrays.asList("  Heat the beans ", " ", null), List.of("vegan", "Vegan", "Gluten Free"));

        Recipe recipe = service.createRecipe("acct-1", request);

        assertEquals(List.of("Heat the beans"), recipe.getSteps());
        assertEquals(List.of("vegan", "gluten-free"), recipe.getTags());
    }

    @Test
    void previewDoesNotSave() {
        Recipe preview = service.preview(chickenBowl("Chicken Bowl"));

        assertEquals(386, preview.calculateNutritionPerServing().calories());
        assertTrue(repository.findByOwner("acct-1").isEmpty());
    }

    @Test
    void othersCantSeeOrChangeMyRecipe() {
        String id = service.createRecipe("acct-1", chickenBowl("Mine")).getRecipeId();

        assertEquals("Mine", service.getRecipe("acct-1", id).getName());
        assertStatus(HttpStatus.NOT_FOUND, () -> service.getRecipe("acct-2", id));
        assertStatus(HttpStatus.NOT_FOUND, () -> service.updateRecipe("acct-2", id, chickenBowl("Stolen")));
        assertStatus(HttpStatus.NOT_FOUND, () -> service.deleteRecipe("acct-2", id));
        assertEquals("Mine", service.getRecipe("acct-1", id).getName());
    }

    @Test
    void builtInsAreVisibleButReadOnly() {
        assertEquals("Bean Tacos", service.getRecipe("acct-1", "tacos").getName());
        assertStatus(HttpStatus.FORBIDDEN, () -> service.updateRecipe("acct-1", "tacos", chickenBowl("Mine now")));
        assertStatus(HttpStatus.FORBIDDEN, () -> service.deleteRecipe("acct-1", "tacos"));
    }

    @Test
    void visibleListIsBuiltInsThenMine() {
        service.createRecipe("acct-1", chickenBowl("Mine"));
        service.createRecipe("acct-2", chickenBowl("Theirs"));

        List<String> names = service.getVisibleRecipes("acct-1").stream().map(Recipe::getName).toList();

        assertEquals(List.of("Bean Tacos", "Mine"), names);
        assertEquals(1, service.getMyRecipes("acct-1").size());
    }

    @Test
    void updateReplacesTheRecipeAndKeepsItsId() {
        String id = service.createRecipe("acct-1", chickenBowl("Old Name")).getRecipeId();

        Recipe updated = service.updateRecipe("acct-1", id, chickenBowl("New Name"));

        assertEquals(id, updated.getRecipeId());
        assertEquals("acct-1", updated.getOwnerAccountId());
        assertEquals(List.of("New Name"), service.getMyRecipes("acct-1").stream().map(Recipe::getName).toList());
    }

    @Test
    void deleteRemovesIt() {
        String id = service.createRecipe("acct-1", chickenBowl("Gone Soon")).getRecipeId();

        service.deleteRecipe("acct-1", id);

        assertStatus(HttpStatus.NOT_FOUND, () -> service.getRecipe("acct-1", id));
    }

    @Test
    void recipeLimitPerAccount() {
        for (int i = 0; i < RecipeService.MAX_RECIPES_PER_ACCOUNT; i++) {
            service.createRecipe("acct-1", chickenBowl("Bowl " + i));
        }

        assertStatus(HttpStatus.BAD_REQUEST, () -> service.createRecipe("acct-1", chickenBowl("One Too Many")));
    }

    @Test
    void foodSearchSkipsShortSearchesAndUnknownFoodsAre404() {
        assertTrue(service.searchFoods("b", 5).isEmpty());
        assertEquals("black-beans", service.searchFoods(" black ", 5).get(0).getFoodId());
        assertStatus(HttpStatus.NOT_FOUND, () -> service.getFood("unicorn"));
    }
}

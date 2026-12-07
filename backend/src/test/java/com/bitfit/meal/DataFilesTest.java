package com.bitfit.meal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

import com.bitfit.model.Food;
import com.bitfit.model.FoodItem;
import com.bitfit.model.Food.FoodPortion;
import com.bitfit.model.Recipe;

// makes sure resources/foods.json and resources/recipes.json load and fit together
public class DataFilesTest {

    private final FoodCatalog catalog = new FoodCatalog();
    private final List<Recipe> recipes = catalog.builtInRecipes();

    @Test
    void foodsLoadWithUniqueIdsAndRealPortions() {
        Set<String> ids = new HashSet<>();
        assertFalse(catalog.allFoods().isEmpty());
        for (Food food : catalog.allFoods()) {
            assertTrue(ids.add(food.getFoodId()), "duplicate food " + food.getFoodId());
            assertTrue(food.getCaloriesPer100g() >= 0, food.getFoodId() + " has negative calories");
            for (FoodPortion portion : food.getPortions()) {
                assertTrue(portion.getGrams() > 0, food.getFoodId() + " has an empty portion");
            }
        }
    }

    @Test
    void searchFindsFoods() {
        assertEquals("chicken-breast", catalog.searchFoods("chicken breast", 5).get(0).getFoodId());
        assertTrue(catalog.searchFoods("zzz", 5).isEmpty());
    }

    @Test
    void builtInRecipesAreFilledInFromTheFoods() {
        Set<String> ids = new HashSet<>();
        assertFalse(recipes.isEmpty());
        for (Recipe recipe : recipes) {
            assertTrue(ids.add(recipe.getRecipeId()), "duplicate recipe " + recipe.getRecipeId());
            assertTrue(Recipe.MEAL_TYPES.contains(recipe.getMealType()), recipe.getRecipeId() + " has a bad meal type");
            assertTrue(Recipe.TAGS.containsAll(recipe.getTags()), recipe.getRecipeId() + " has an unknown tag");
            for (FoodItem item : recipe.getIngredients()) {
                assertTrue(item.getCalories() > 0, recipe.getRecipeId() + ": " + item.getName() + " has no calories");
            }
            int calories = recipe.calculateNutritionPerServing().calories();
            assertTrue(calories >= 100 && calories <= 900, recipe.getRecipeId() + " has " + calories + " cal per serving");
        }
    }
}

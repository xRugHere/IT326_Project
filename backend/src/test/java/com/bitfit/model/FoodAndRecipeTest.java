package com.bitfit.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.bitfit.model.Food.FoodPortion;

public class FoodAndRecipeTest {

    // run without maven: compile with junit on the classpath and run this class
    public static void main(String[] args) {
        FoodAndRecipeTest tests = new FoodAndRecipeTest();
        tests.gramsForEveryUnit();
        tests.unknownUnitThrowsAndListsTheGoodOnes();
        tests.foodItemMacrosAreScaledFromPer100g();
        tests.nutritionAddsUpAndSplitsIntoServings();
        tests.recipeAddsUpItsIngredients();
        tests.toMealIsOneServing();
        System.out.println("All Food and Recipe tests passed.");
    }

    private static final Food CHICKEN = new Food("chicken-breast", "Chicken breast, raw", "protein", 120, 22.5, 0, 2.6, List.of());
    private static final Food RICE = new Food("white-rice", "White rice, cooked", "grain", 130, 2.7, 28.2, 0.3,
            List.of(new FoodPortion("1 cup", 158)));
    private static final Food EGG = new Food("egg", "Egg, whole", "protein", 143, 12.6, 0.7, 9.5,
            List.of(new FoodPortion("1 large", 50)));

    @Test
    void gramsForEveryUnit() {
        assertEquals(50.0, EGG.gramsFor(50, "g"));
        assertEquals(Food.GRAMS_PER_OZ * 2, EGG.gramsFor(2, "oz"));
        assertEquals(100.0, EGG.gramsFor(2, "1 large"));
        assertEquals(100.0, EGG.gramsFor(2, " 1 LARGE "));
    }

    @Test
    void unknownUnitThrowsAndListsTheGoodOnes() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> EGG.gramsFor(1, "cup"));

        assertTrue(e.getMessage().contains("g, oz, 1 large"), e.getMessage());
    }

    @Test
    void foodItemMacrosAreScaledFromPer100g() {
        FoodItem item = CHICKEN.toFoodItem(150, "g");

        assertEquals("chicken-breast", item.getFoodId());
        assertEquals("Chicken breast, raw", item.getName());
        assertEquals(150.0, item.getAmount());
        assertEquals("g", item.getUnit());
        assertEquals(180, item.getCalories());
        assertEquals(33.8, item.getProtein());   // 33.75 rounded
        assertEquals(0.0, item.getCarbs());
        assertEquals(3.9, item.getFat());
    }

    @Test
    void nutritionAddsUpAndSplitsIntoServings() {
        Nutrition total = Nutrition.of(List.of(CHICKEN.toFoodItem(300, "g"), RICE.toFoodItem(2, "1 cup")));

        assertEquals(new Nutrition(771, 76.0, 89.1, 8.7), total);
        assertEquals(new Nutrition(257, 25.3, 29.7, 2.9), total.dividedBy(3));
        assertEquals(total, total.dividedBy(0));   // 0 servings acts like 1
    }

    @Test
    void recipeAddsUpItsIngredients() {
        Recipe bowl = new Recipe("r1", null, "Chicken Bowl", "lunch", 2,
                List.of(CHICKEN.toFoodItem(300, "g"), RICE.toFoodItem(2, "1 cup")), List.of());

        assertEquals(771, bowl.calculateTotalNutrition().calories());
        assertEquals(386, bowl.calculateNutritionPerServing().calories());
    }

    @Test
    void toMealIsOneServing() {
        Recipe bowl = new Recipe("r1", null, "Chicken Bowl", "lunch", 2,
                List.of(CHICKEN.toFoodItem(300, "g"), RICE.toFoodItem(2, "1 cup")), List.of());

        Meal meal = bowl.toMeal("m1");

        assertEquals("Chicken Bowl", meal.getName());
        assertEquals("lunch", meal.getMealType());
        assertEquals(386, meal.calculateTotalCalories());
        assertEquals(150.0, meal.getFoodItems().get(0).getAmount());
        assertEquals(1.0, meal.getFoodItems().get(1).getAmount());
        assertEquals("1 cup", meal.getFoodItems().get(1).getUnit());
        assertEquals("white-rice", meal.getFoodItems().get(1).getFoodId());
    }
}

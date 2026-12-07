package com.bitfit.model;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * a reusable meal: a list of food items, how many servings it makes, and the steps.
 * built-in recipes come from resources/recipes.json and have no owner,
 * users' own recipes have their account id as the owner and only they can see them.
 *
 * nutrition is never stored, it's always added up from the food items (the "calculate" names
 * keep firestore from saving it)
 */
public class Recipe {

    public static final Set<String> MEAL_TYPES = Set.of("breakfast", "lunch", "dinner", "snack");
    public static final Set<String> TAGS = Set.of("vegetarian", "vegan", "gluten-free", "dairy-free", "keto", "high-protein", "quick");

    private String recipeId;
    private String ownerAccountId;    // null for built-in recipes
    private String name;
    private String mealType;          // one of MEAL_TYPES
    private List<FoodItem> ingredients = new ArrayList<>();
    private List<String> steps = new ArrayList<>();
    private List<String> tags = new ArrayList<>();   // from TAGS
    private int minutes;
    private int servings = 1;
    private long updatedAt;

    public Recipe() {
    }

    public Recipe(String recipeId, String ownerAccountId, String name, String mealType, int servings,
                  List<FoodItem> ingredients, List<String> tags) {
        this.recipeId = recipeId;
        this.ownerAccountId = ownerAccountId;
        this.name = name;
        this.mealType = mealType;
        this.servings = servings;
        setIngredients(ingredients);
        setTags(tags);
    }

    public Nutrition calculateTotalNutrition() {
        return Nutrition.of(ingredients);
    }

    public Nutrition calculateNutritionPerServing() {
        return calculateTotalNutrition().dividedBy(servings);
    }

    // one serving of this recipe as a Meal for a meal plan. every food item gets scaled down to
    // one serving, so the meal's calories match calculateNutritionPerServing()
    public Meal toMeal(String mealId) {
        Meal meal = new Meal(mealId, name, mealType);
        int by = Math.max(1, servings);
        for (FoodItem item : ingredients) {
            if (item == null) {
                continue;
            }
            FoodItem share = new FoodItem(item.getName(), Nutrition.round1(item.getAmount() / by), item.getUnit(),
                    (int) Math.round((double) item.getCalories() / by),
                    Nutrition.round1(item.getProtein() / by),
                    Nutrition.round1(item.getCarbs() / by),
                    Nutrition.round1(item.getFat() / by));
            share.setFoodId(item.getFoodId());
            meal.addFoodItem(share);
        }
        return meal;
    }

    public String getRecipeId() { return recipeId; }
    public void setRecipeId(String recipeId) { this.recipeId = recipeId; }

    public String getOwnerAccountId() { return ownerAccountId; }
    public void setOwnerAccountId(String ownerAccountId) { this.ownerAccountId = ownerAccountId; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getMealType() { return mealType; }
    public void setMealType(String mealType) { this.mealType = mealType; }

    public List<FoodItem> getIngredients() { return ingredients; }
    public void setIngredients(List<FoodItem> ingredients) { this.ingredients = ingredients == null ? new ArrayList<>() : ingredients; }

    public List<String> getSteps() { return steps; }
    public void setSteps(List<String> steps) { this.steps = steps == null ? new ArrayList<>() : steps; }

    public List<String> getTags() { return tags; }
    public void setTags(List<String> tags) { this.tags = tags == null ? new ArrayList<>() : tags; }

    public int getMinutes() { return minutes; }
    public void setMinutes(int minutes) { this.minutes = minutes; }

    public int getServings() { return servings; }
    public void setServings(int servings) { this.servings = servings; }

    public long getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(long updatedAt) { this.updatedAt = updatedAt; }
}

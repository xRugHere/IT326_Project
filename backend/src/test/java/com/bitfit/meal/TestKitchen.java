package com.bitfit.meal;

import java.util.List;

import com.bitfit.model.Food;
import com.bitfit.model.FoodItem;
import com.bitfit.model.Food.FoodPortion;
import com.bitfit.model.Recipe;

// small made up foods catalog the meal tests share, so they don't depend on the json files
final class TestKitchen {

    static final Food OATS = food("oats", "Rolled oats", 379, 13.2, 67.7, 6.5, "1/2 cup", 40);
    static final Food PEANUT_BUTTER = food("peanut-butter", "Peanut butter", 588, 25, 20, 50, "1 tbsp", 16);
    static final Food MILK = food("milk", "Milk, 2%", 50, 3.3, 4.8, 2, "1 cup", 244);
    static final Food EGG = food("egg", "Egg, whole", 143, 12.6, 0.7, 9.5, "1 large", 50);
    static final Food SPINACH = food("spinach", "Spinach", 23, 2.9, 3.6, 0.4, "1 cup", 30);
    static final Food CHICKEN = food("chicken-breast", "Chicken breast, raw", 120, 22.5, 0, 2.6, null, 0);
    static final Food RICE = food("white-rice", "White rice, cooked", 130, 2.7, 28.2, 0.3, "1 cup", 158);
    static final Food BROCCOLI = food("broccoli", "Broccoli", 34, 2.8, 6.6, 0.4, null, 0);
    static final Food BEANS = food("black-beans", "Black beans, cooked", 132, 8.9, 23.7, 0.5, "1 cup", 172);
    static final Food TORTILLA = food("corn-tortilla", "Corn tortilla", 218, 5.7, 44.6, 2.9, "1 tortilla", 26);
    static final Food SALMON = food("salmon", "Salmon, raw", 208, 20, 0, 13, "1 fillet", 170);
    static final Food SWEET_POTATO = food("sweet-potato", "Sweet potato", 86, 1.6, 20.1, 0.1, null, 0);
    static final Food PORK = food("pork-loin", "Pork loin chop, raw", 143, 21, 0, 5.7, null, 0);
    static final Food PASTA = food("pasta", "Pasta, dry", 371, 13, 75, 1.5, null, 0);
    static final Food SHRIMP = food("shrimp", "Shrimp, raw", 85, 20, 0, 0.5, null, 0);
    static final Food PARMESAN = food("parmesan", "Parmesan cheese, grated", 431, 38.5, 4.1, 28.6, "1 tbsp", 5);

    static final List<Food> FOODS = List.of(OATS, PEANUT_BUTTER, MILK, EGG, SPINACH, CHICKEN, RICE, BROCCOLI,
            BEANS, TORTILLA, SALMON, SWEET_POTATO, PORK, PASTA, SHRIMP, PARMESAN);

    private TestKitchen() {
    }

    static FoodCatalog foods() {
        return new FoodCatalog(FOODS, List.of());
    }

    // a built-in recipe (no owner)
    static Recipe recipe(String id, String name, String mealType, List<String> tags, FoodItem... items) {
        return new Recipe(id, null, name, mealType, 1, List.of(items), tags);
    }

    private static Food food(String id, String name, double calories, double protein, double carbs, double fat,
                             String portion, double grams) {
        List<FoodPortion> portions = portion == null ? List.of() : List.of(new FoodPortion(portion, grams));
        return new Food(id, name, "test", calories, protein, carbs, fat, portions);
    }
}

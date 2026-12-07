package com.bitfit.model;

import java.util.List;

/** calories and macros added up, for a whole recipe or one serving of it */
public record Nutrition(int calories, double protein, double carbs, double fat) {

    public static final Nutrition ZERO = new Nutrition(0, 0, 0, 0);

    // adds up every food item's numbers
    public static Nutrition of(List<FoodItem> items) {
        int calories = 0;
        double protein = 0;
        double carbs = 0;
        double fat = 0;
        if (items != null) {
            for (FoodItem item : items) {
                if (item != null) {
                    calories += item.getCalories();
                    protein += item.getProtein();
                    carbs += item.getCarbs();
                    fat += item.getFat();
                }
            }
        }
        return new Nutrition(calories, round1(protein), round1(carbs), round1(fat));
    }

    public Nutrition dividedBy(int servings) {
        int by = Math.max(1, servings);
        return new Nutrition((int) Math.round((double) calories / by), round1(protein / by), round1(carbs / by), round1(fat / by));
    }

    // one decimal place, so 33.75 g shows as 33.8 g
    public static double round1(double value) {
        return Math.round(value * 10) / 10.0;
    }
}

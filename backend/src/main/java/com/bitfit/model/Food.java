package com.bitfit.model;

import java.util.ArrayList;
import java.util.List;

/**
 * one food in the foods catalog (resources/foods.json) with its macros per 100 g.
 * recipes and custom meals are built out of these, and their macros get added up from here
 */
public class Food {

    public static final double GRAMS_PER_OZ = 28.3495;

    private String foodId;
    private String name;
    private String category;          // "protein", "grain", "fruit", ...
    private double caloriesPer100g;
    private double proteinPer100g;
    private double carbsPer100g;
    private double fatPer100g;
    private List<FoodPortion> portions = new ArrayList<>();   // extra units besides g and oz

    public Food() {
    }

    public Food(String foodId, String name, String category, double caloriesPer100g, double proteinPer100g,
                double carbsPer100g, double fatPer100g, List<FoodPortion> portions) {
        this.foodId = foodId;
        this.name = name;
        this.category = category;
        this.caloriesPer100g = caloriesPer100g;
        this.proteinPer100g = proteinPer100g;
        this.carbsPer100g = carbsPer100g;
        this.fatPer100g = fatPer100g;
        setPortions(portions);
    }

    /**
     * how many grams an amount is. unit can be "g", "oz" or one of this food's portion labels
     * (any case). throws IllegalArgumentException for anything else
     */
    public double gramsFor(double amount, String unit) {
        String wanted = unit == null ? "" : unit.trim();
        if (wanted.equalsIgnoreCase("g")) {
            return amount;
        }
        if (wanted.equalsIgnoreCase("oz")) {
            return amount * GRAMS_PER_OZ;
        }
        for (FoodPortion portion : portions) {
            if (portion != null && portion.getLabel() != null && portion.getLabel().equalsIgnoreCase(wanted)) {
                return amount * portion.getGrams();
            }
        }
        throw new IllegalArgumentException(name + " can't be measured in '" + wanted + "'. Use " + String.join(", ", unitNames()));
    }

    /** every unit gramsFor accepts for this food */
    public List<String> unitNames() {
        List<String> units = new ArrayList<>(List.of("g", "oz"));
        for (FoodPortion portion : portions) {
            if (portion != null && portion.getLabel() != null) {
                units.add(portion.getLabel());
            }
        }
        return units;
    }

    // makes the FoodItem for an amount of this food, with its macros worked out from the per 100 g numbers
    public FoodItem toFoodItem(double amount, String unit) {
        double scale = gramsFor(amount, unit) / 100.0;
        FoodItem item = new FoodItem(name, amount, matchingUnit(unit),
                (int) Math.round(caloriesPer100g * scale),
                Nutrition.round1(proteinPer100g * scale),
                Nutrition.round1(carbsPer100g * scale),
                Nutrition.round1(fatPer100g * scale));
        item.setFoodId(foodId);
        return item;
    }

    // stores the unit the way the food spells it, so "1 LARGE" is saved as "1 large"
    private String matchingUnit(String unit) {
        String wanted = unit.trim();
        return unitNames().stream().filter(name -> name.equalsIgnoreCase(wanted)).findFirst().orElse(wanted);
    }

    public String getFoodId() { return foodId; }
    public void setFoodId(String foodId) { this.foodId = foodId; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }

    public double getCaloriesPer100g() { return caloriesPer100g; }
    public void setCaloriesPer100g(double caloriesPer100g) { this.caloriesPer100g = caloriesPer100g; }

    public double getProteinPer100g() { return proteinPer100g; }
    public void setProteinPer100g(double proteinPer100g) { this.proteinPer100g = proteinPer100g; }

    public double getCarbsPer100g() { return carbsPer100g; }
    public void setCarbsPer100g(double carbsPer100g) { this.carbsPer100g = carbsPer100g; }

    public double getFatPer100g() { return fatPer100g; }
    public void setFatPer100g(double fatPer100g) { this.fatPer100g = fatPer100g; }

    public List<FoodPortion> getPortions() { return portions; }
    public void setPortions(List<FoodPortion> portions) { this.portions = portions == null ? new ArrayList<>() : portions; }

    /** a common amount of a food and how much it weighs, like "1 large" egg = 50 g */
    public static class FoodPortion {

        private String label;
        private double grams;

        public FoodPortion() {
        }

        public FoodPortion(String label, double grams) {
            this.label = label;
            this.grams = grams;
        }

        public String getLabel() { return label; }
        public void setLabel(String label) { this.label = label; }

        public double getGrams() { return grams; }
        public void setGrams(double grams) { this.grams = grams; }
    }
}

package com.bitfit.model;

import java.util.HashMap;
import java.util.Map;

/**
 * someone's meal plan for the week, repeats every week like the workout plan. days are keyed
 * MONDAY-SUNDAY and each day has a recipe id for breakfast, lunch, dinner and snack (null = nothing planned).
 * stored in firestore as one document per account in "mealPlans", document id = account id
 */
public class WeeklyMealPlan {

    private String accountId;
    private Map<String, DayMeals> days = new HashMap<>();
    private long updatedAt;

    public WeeklyMealPlan() {
    }

    public WeeklyMealPlan(String accountId) {
        this.accountId = accountId;
    }

    /** the recipe planned for this day and meal, or null */
    public String recipeFor(String day, String mealType) {
        DayMeals meals = days == null ? null : days.get(day);
        return meals == null ? null : meals.recipeFor(mealType);
    }

    /** sets one meal, null clears it. a day with nothing left gets dropped */
    public void plan(String day, String mealType, String recipeId) {
        if (days == null) {
            days = new HashMap<>();
        }
        DayMeals meals = days.computeIfAbsent(day, d -> new DayMeals());
        meals.plan(mealType, recipeId);
        if (meals.isEmpty()) {
            days.remove(day);
        }
    }

    public String getAccountId() { return accountId; }
    public void setAccountId(String accountId) { this.accountId = accountId; }

    public Map<String, DayMeals> getDays() { return days; }
    public void setDays(Map<String, DayMeals> days) { this.days = days == null ? new HashMap<>() : days; }

    public long getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(long updatedAt) { this.updatedAt = updatedAt; }

    /** one day's meals, each one a recipe id or null */
    public static class DayMeals {

        private String breakfast;
        private String lunch;
        private String dinner;
        private String snack;

        public DayMeals() {
        }

        String recipeFor(String mealType) {
            return switch (mealType) {
                case "breakfast" -> breakfast;
                case "lunch" -> lunch;
                case "dinner" -> dinner;
                case "snack" -> snack;
                default -> null;
            };
        }

        void plan(String mealType, String recipeId) {
            switch (mealType) {
                case "breakfast" -> breakfast = recipeId;
                case "lunch" -> lunch = recipeId;
                case "dinner" -> dinner = recipeId;
                case "snack" -> snack = recipeId;
                default -> throw new IllegalArgumentException("Unknown meal type: " + mealType);
            }
        }

        boolean isEmpty() {
            return breakfast == null && lunch == null && dinner == null && snack == null;
        }

        public String getBreakfast() { return breakfast; }
        public void setBreakfast(String breakfast) { this.breakfast = breakfast; }

        public String getLunch() { return lunch; }
        public void setLunch(String lunch) { this.lunch = lunch; }

        public String getDinner() { return dinner; }
        public void setDinner(String dinner) { this.dinner = dinner; }

        public String getSnack() { return snack; }
        public void setSnack(String snack) { this.snack = snack; }
    }
}

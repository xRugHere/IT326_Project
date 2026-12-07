package com.bitfit.model;

import java.util.ArrayList;
import java.util.List;

/** Tracks a user's points, rank, workouts and calories. Each Account owns one Progress, which holds the Rank. */
public class Progress {

    private int totalPoints;
    private Rank rank;                                          // TODO: start new users at Rank.forPoints(0)
    private int workoutsCompleted;
    private List<String> workoutHistory = new ArrayList<>();   // IDs of logged workouts
    private int caloriesToday;
    private List<Integer> calorieHistory = new ArrayList<>();  // one total per past day

    public Progress() {
        this.rank = Rank.forPoints(0);
    }

    /** Adds points and updates the rank. Returns true if the user moved up a rank. */
    public boolean addPoints(int points) {
        if (points < 0) {
            throw new IllegalArgumentException("Points cannot be negative");
        }

        Rank previousRank = rank == null ? Rank.forPoints(totalPoints) : rank;
        long updatedPoints = (long) totalPoints + points;
        totalPoints = (int) Math.min((long) Integer.MAX_VALUE, updatedPoints);
        rank = Rank.forPoints(totalPoints);
        return rank.outranks(previousRank);
    }

    /** Records a completed workout and awards its points. Returns true if the user ranked up. */
    public boolean recordWorkout(String workoutLogId, int pointsEarned) {
        if (workoutLogId == null || workoutLogId.trim().isEmpty()) {
            throw new IllegalArgumentException("Workout log ID is required");
        }
        if (pointsEarned < 0) {
            throw new IllegalArgumentException("Points cannot be negative");
        }
        if (workoutHistory == null) {
            workoutHistory = new ArrayList<>();
        }
        if (workoutHistory.contains(workoutLogId)) {
            return false;
        }

        workoutHistory.add(workoutLogId);
        workoutsCompleted++;
        return addPoints(pointsEarned);
    }

    /** Adds a meal's calories to today's total. */
    public void recordMeal(int calories) {
        if (calories < 0) {
            throw new IllegalArgumentException("Calories cannot be negative");
        }
        caloriesToday += calories;
    }

    /** Saves today's calorie total to the history and resets it to 0. */
    public void startNewDay() {
        if (calorieHistory == null) {
            calorieHistory = new ArrayList<>();
        }
        calorieHistory.add(caloriesToday);
        caloriesToday = 0;
    }

    public int getTotalPoints() { return totalPoints; }
    public void setTotalPoints(int totalPoints) {
        if (totalPoints < 0) {
            throw new IllegalArgumentException("Points cannot be negative");
        }
        this.totalPoints = totalPoints;
        this.rank = Rank.forPoints(totalPoints);
    }

    public Rank getRank() { return rank; }
    public void setRank(Rank rank) { this.rank = rank; }

    public int getWorkoutsCompleted() { return workoutsCompleted; }
    public void setWorkoutsCompleted(int workoutsCompleted) { this.workoutsCompleted = workoutsCompleted; }

    public List<String> getWorkoutHistory() { return workoutHistory; }
    public void setWorkoutHistory(List<String> workoutHistory) { this.workoutHistory = workoutHistory; }

    public int getCaloriesToday() { return caloriesToday; }
    public void setCaloriesToday(int caloriesToday) { this.caloriesToday = caloriesToday; }

    public List<Integer> getCalorieHistory() { return calorieHistory; }
    public void setCalorieHistory(List<Integer> calorieHistory) { this.calorieHistory = calorieHistory; }
}

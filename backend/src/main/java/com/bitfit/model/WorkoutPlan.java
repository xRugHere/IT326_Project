package com.bitfit.model;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;

/**
 * The workout half of a {@link WeeklyPlan}: a template that repeats every week, with one
 * workout per day. A day with no workout is a rest day.
 *
 * Days are stored by name ("MONDAY" ... "SUNDAY") because Firestore map keys must be strings.
 */
public class WorkoutPlan {

    private FitnessGoal goal;
    private Map<String, Workout> days = new HashMap<>();
    // goal picked for each week (SRS 3.1.24), keyed by that week's Monday like "2026-11-30".
    // past weeks are kept so progress can show what the goal was
    private Map<String, FitnessGoal> goalsByWeek = new HashMap<>();

    public WorkoutPlan() {
    }

    public WorkoutPlan(FitnessGoal goal) {
        this.goal = goal;
    }

    /** Sets or replaces the workout for a day. */
    public void setDay(DayOfWeek day, Workout workout) {
        days.put(day.name(), workout);
    }

    /** Makes the day a rest day. Returns true if a workout was removed. */
    public boolean clearDay(DayOfWeek day) {
        return days.remove(day.name()) != null;
    }

    /** The workout planned for a day, or null on a rest day. */
    public Workout workoutFor(DayOfWeek day) {
        return days.get(day.name());
    }

    /** Sets the goal for the week that starts on this Monday, and makes it the current goal. */
    public void setGoalForWeek(LocalDate monday, FitnessGoal goal) {
        goalsByWeek.put(monday.toString(), goal);
        this.goal = goal;
    }

    /** The goal for the week that starts on this Monday, or null if none was picked. */
    public FitnessGoal goalForWeek(LocalDate monday) {
        return goalsByWeek.get(monday.toString());
    }

    public Map<String, FitnessGoal> getGoalsByWeek() { return goalsByWeek; }
    public void setGoalsByWeek(Map<String, FitnessGoal> goalsByWeek) { this.goalsByWeek = goalsByWeek; }

    public FitnessGoal getGoal() { return goal; }
    public void setGoal(FitnessGoal goal) { this.goal = goal; }

    public Map<String, Workout> getDays() { return days; }
    public void setDays(Map<String, Workout> days) { this.days = days; }
}

package com.bitfit.plan;

import java.util.HashMap;
import java.util.Map;

import com.bitfit.model.ExerciseSet;
import com.bitfit.model.FitnessGoal;
import com.bitfit.model.Workout;
import com.bitfit.model.weightedExercise;

/**
 * Starter plans for Create Workout Plan (SRS 3.1.11), one per goal. Same plans as
 * frontend/src/workouts/templates.ts. Weights start at 0 so the user fills in their own,
 * and days that aren't listed are rest days. The number after the day's name is the rest
 * between sets in seconds for every exercise that day.
 */
final class PlanTemplates {

    private PlanTemplates() {
    }

    /** A new plan for the goal, built fresh each time so editing it never changes the template. */
    static Map<String, Workout> forGoal(FitnessGoal goal) {
        Map<String, Workout> days = new HashMap<>();
        switch (goal) {
            case BUILD_MUSCLE -> {
                days.put("MONDAY", workout("Push Day", 90, ex("Bench Press", 4, 8), ex("Shoulder Press", 3, 10),
                        ex("Incline Dumbbell Press", 3, 10), ex("Tricep Pushdown", 3, 12)));
                days.put("TUESDAY", workout("Pull Day", 90, ex("Barbell Row", 4, 8), ex("Pull-ups", 3, 8),
                        ex("Lat Pulldown", 3, 10), ex("Bicep Curl", 3, 12)));
                days.put("WEDNESDAY", workout("Leg Day", 120, ex("Squat", 4, 8), ex("Romanian Deadlift", 3, 10),
                        ex("Leg Press", 3, 10), ex("Calf Raise", 3, 15)));
                days.put("FRIDAY", workout("Upper Body", 90, ex("Bench Press", 3, 8), ex("Barbell Row", 3, 8),
                        ex("Shoulder Press", 3, 10), ex("Bicep Curl", 3, 12)));
                days.put("SATURDAY", workout("Lower Body", 120, ex("Deadlift", 3, 5), ex("Lunges", 3, 10),
                        ex("Leg Curl", 3, 12), ex("Calf Raise", 3, 15)));
            }
            case LOSE_WEIGHT -> {
                days.put("MONDAY", workout("Full Body A", 45, ex("Goblet Squat", 3, 15), ex("Push-ups", 3, 15),
                        ex("Dumbbell Row", 3, 15), ex("Jumping Jacks", 3, 30)));
                days.put("TUESDAY", workout("Cardio", 30, ex("Burpees", 4, 12), ex("Mountain Climbers", 4, 30),
                        ex("High Knees", 4, 30)));
                days.put("WEDNESDAY", workout("Full Body B", 45, ex("Lunges", 3, 15), ex("Shoulder Press", 3, 15),
                        ex("Lat Pulldown", 3, 15), ex("Plank Jacks", 3, 20)));
                days.put("FRIDAY", workout("Full Body C", 45, ex("Deadlift", 3, 12), ex("Push-ups", 3, 15),
                        ex("Kettlebell Swing", 3, 20), ex("Jump Squats", 3, 15)));
                days.put("SATURDAY", workout("Cardio", 30, ex("Burpees", 4, 12), ex("Jump Rope", 4, 50),
                        ex("Mountain Climbers", 4, 30)));
            }
            case GAIN_WEIGHT -> {
                days.put("MONDAY", workout("Heavy Upper", 180, ex("Bench Press", 5, 5), ex("Barbell Row", 5, 5),
                        ex("Shoulder Press", 3, 8)));
                days.put("TUESDAY", workout("Heavy Lower", 180, ex("Squat", 5, 5), ex("Romanian Deadlift", 3, 8),
                        ex("Leg Press", 3, 10)));
                days.put("THURSDAY", workout("Upper Volume", 90, ex("Incline Dumbbell Press", 4, 10), ex("Pull-ups", 4, 8),
                        ex("Dips", 3, 10), ex("Bicep Curl", 3, 12)));
                days.put("FRIDAY", workout("Lower Volume", 120, ex("Deadlift", 3, 5), ex("Lunges", 3, 10),
                        ex("Calf Raise", 4, 15)));
            }
            case MAINTAIN_WEIGHT -> {
                days.put("MONDAY", workout("Full Body A", 60, ex("Squat", 3, 10), ex("Bench Press", 3, 10),
                        ex("Barbell Row", 3, 10), ex("Plank", 3, 30)));
                days.put("WEDNESDAY", workout("Full Body B", 60, ex("Deadlift", 3, 8), ex("Shoulder Press", 3, 10),
                        ex("Pull-ups", 3, 8), ex("Lunges", 3, 10)));
                days.put("FRIDAY", workout("Full Body C", 60, ex("Goblet Squat", 3, 12), ex("Push-ups", 3, 15),
                        ex("Dumbbell Row", 3, 12), ex("Jumping Jacks", 3, 30)));
            }
        }
        return days;
    }

    private static Workout workout(String name, int restSeconds, weightedExercise... exercises) {
        Workout workout = new Workout(null, name);
        for (weightedExercise exercise : exercises) {
            exercise.setRestSeconds(restSeconds);
            workout.addWeigthedExercise(exercise);
        }
        return workout;
    }

    // an exercise with the same reps every set, all at 0 lbs
    private static weightedExercise ex(String name, int sets, int reps) {
        weightedExercise exercise = new weightedExercise(name);
        for (int i = 0; i < sets; i++) {
            exercise.addSet(new ExerciseSet(reps, 0));
        }
        return exercise;
    }
}

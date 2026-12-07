package com.bitfit.model;

import java.util.ArrayList;
import java.util.List;

/** A single workout made up of one or more exercises. */
public class Workout {

    private String workoutId;
    private String name;
    // weighted exercises only, so the json from the site and firestore can build them back up
    // (neither can make an abstractExercise). bodyweight sets just use 0 lbs
    private List<weightedExercise> exercises = new ArrayList<>();

    public Workout() {
    }

    public Workout(String workoutId, String name) {
        this.workoutId = workoutId;
        this.name = name;
    }

    public void addWeigthedExercise(weightedExercise exercise) {
        exercises.add(exercise);
    }
    // turns each rep count into a 0 lb set so it fits in the same list
    public void addWeightlessExercise(weightlessExercise exercise) {
        weightedExercise asWeighted = new weightedExercise(exercise.getName());
        asWeighted.setTime(exercise.getTime());
        for (Integer reps : exercise.getSets()) {
            asWeighted.addSet(new ExerciseSet(reps == null ? 0 : reps, 0));
        }
        exercises.add(asWeighted);
    }

    /** Returns true if an exercise was removed. */
    public boolean removeExercise(String exerciseName) {
        return exercises.removeIf(exercise -> exerciseName.equalsIgnoreCase(exercise.getName()));
    }

    public String getWorkoutId() { return workoutId; }
    public void setWorkoutId(String workoutId) { this.workoutId = workoutId; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public List<weightedExercise> getExercises() { return exercises; }
    public void setExercises(List<weightedExercise> exercises) { this.exercises = exercises; }
}

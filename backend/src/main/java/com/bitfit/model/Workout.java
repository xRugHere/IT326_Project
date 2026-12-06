package com.bitfit.model;

import java.util.ArrayList;
import java.util.List;

import com.bitfit.abstractModels.abstractExercise;

/** A single workout made up of one or more exercises. */
public class Workout {

    private String workoutId;
    private String name;
    //pointer list so it can point to both types of abstracts
    private List<abstractExercise> exercises = new ArrayList<>();

    public Workout() {
    }

    public Workout(String workoutId, String name) {
        this.workoutId = workoutId;
        this.name = name;
    }

    public void addWeigthedExercise(weightedExercise exercise) {
        exercises.add(exercise);
    }
    public void addWeightlessExercise(weightlessExercise exercise) {
        exercises.add(exercise);
    }

    /** Returns true if an exercise was removed. */
    public boolean removeExercise(String exerciseName) {
        return exercises.removeIf(exercise -> exerciseName.equalsIgnoreCase(exercise.getName()));
    }

    public String getWorkoutId() { return workoutId; }
    public void setWorkoutId(String workoutId) { this.workoutId = workoutId; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public List<abstractExercise> getExercises() { return exercises; }
    public void setExercises(List<abstractExercise> exercises) { this.exercises = exercises; }
}

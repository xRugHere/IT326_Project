// pre-programmed exercises the user picks from in Add Workout (SRS 3.1.14),
// grouped by the muscle they focus on so Edit Workout (3.1.15) can show the group too
export const EXERCISE_GROUPS: { muscle: string; exercises: string[] }[] = [
  { muscle: 'CHEST', exercises: ['Bench Press', 'Incline Dumbbell Press', 'Push-ups', 'Dips', 'Chest Fly'] },
  { muscle: 'BACK', exercises: ['Deadlift', 'Barbell Row', 'Dumbbell Row', 'Pull-ups', 'Lat Pulldown'] },
  {
    muscle: 'LEGS',
    exercises: ['Squat', 'Goblet Squat', 'Romanian Deadlift', 'Leg Press', 'Lunges', 'Leg Curl', 'Calf Raise', 'Jump Squats'],
  },
  { muscle: 'SHOULDERS', exercises: ['Shoulder Press', 'Lateral Raise', 'Face Pull'] },
  { muscle: 'ARMS', exercises: ['Bicep Curl', 'Hammer Curl', 'Tricep Pushdown', 'Skull Crushers'] },
  { muscle: 'CORE', exercises: ['Plank', 'Crunches', 'Russian Twist', 'Hanging Leg Raise'] },
  {
    muscle: 'CARDIO',
    exercises: ['Burpees', 'Mountain Climbers', 'High Knees', 'Jumping Jacks', 'Plank Jacks', 'Jump Rope', 'Kettlebell Swing'],
  },
]

// used when an exercise is added without a rest time picked yet
export const DEFAULT_REST_SECONDS = 60
export const MAX_REST_SECONDS = 600

export function isListedExercise(name: string) {
  return EXERCISE_GROUPS.some((group) => group.exercises.includes(name))
}

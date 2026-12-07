import type { Day, Exercise, FitnessGoal, WorkoutPlan } from './types'

// starter plans for Create Workout Plan (SRS 3.1.11), one per goal.
// each exercise is [name, sets, reps], weights start at 0 so the user fills in their own.
// rest is seconds between sets for every exercise that day, heavier days get longer rest
// cardio and planks use reps as a count or seconds since the editor only has reps and weight
type TemplateExercise = [name: string, sets: number, reps: number]
type TemplateDay = { name: string; rest: number; exercises: TemplateExercise[] }

// days left out are rest days
const TEMPLATES: Record<FitnessGoal, Partial<Record<Day, TemplateDay>>> = {
  BUILD_MUSCLE: {
    MONDAY: {
      name: 'Push Day',
      rest: 90,
      exercises: [['Bench Press', 4, 8], ['Shoulder Press', 3, 10], ['Incline Dumbbell Press', 3, 10], ['Tricep Pushdown', 3, 12]],
    },
    TUESDAY: {
      name: 'Pull Day',
      rest: 90,
      exercises: [['Barbell Row', 4, 8], ['Pull-ups', 3, 8], ['Lat Pulldown', 3, 10], ['Bicep Curl', 3, 12]],
    },
    WEDNESDAY: {
      name: 'Leg Day',
      rest: 120,
      exercises: [['Squat', 4, 8], ['Romanian Deadlift', 3, 10], ['Leg Press', 3, 10], ['Calf Raise', 3, 15]],
    },
    FRIDAY: {
      name: 'Upper Body',
      rest: 90,
      exercises: [['Bench Press', 3, 8], ['Barbell Row', 3, 8], ['Shoulder Press', 3, 10], ['Bicep Curl', 3, 12]],
    },
    SATURDAY: {
      name: 'Lower Body',
      rest: 120,
      exercises: [['Deadlift', 3, 5], ['Lunges', 3, 10], ['Leg Curl', 3, 12], ['Calf Raise', 3, 15]],
    },
  },
  LOSE_WEIGHT: {
    MONDAY: {
      name: 'Full Body A',
      rest: 45,
      exercises: [['Goblet Squat', 3, 15], ['Push-ups', 3, 15], ['Dumbbell Row', 3, 15], ['Jumping Jacks', 3, 30]],
    },
    TUESDAY: {
      name: 'Cardio',
      rest: 30,
      exercises: [['Burpees', 4, 12], ['Mountain Climbers', 4, 30], ['High Knees', 4, 30]],
    },
    WEDNESDAY: {
      name: 'Full Body B',
      rest: 45,
      exercises: [['Lunges', 3, 15], ['Shoulder Press', 3, 15], ['Lat Pulldown', 3, 15], ['Plank Jacks', 3, 20]],
    },
    FRIDAY: {
      name: 'Full Body C',
      rest: 45,
      exercises: [['Deadlift', 3, 12], ['Push-ups', 3, 15], ['Kettlebell Swing', 3, 20], ['Jump Squats', 3, 15]],
    },
    SATURDAY: {
      name: 'Cardio',
      rest: 30,
      exercises: [['Burpees', 4, 12], ['Jump Rope', 4, 50], ['Mountain Climbers', 4, 30]],
    },
  },
  GAIN_WEIGHT: {
    MONDAY: {
      name: 'Heavy Upper',
      rest: 180,
      exercises: [['Bench Press', 5, 5], ['Barbell Row', 5, 5], ['Shoulder Press', 3, 8]],
    },
    TUESDAY: {
      name: 'Heavy Lower',
      rest: 180,
      exercises: [['Squat', 5, 5], ['Romanian Deadlift', 3, 8], ['Leg Press', 3, 10]],
    },
    THURSDAY: {
      name: 'Upper Volume',
      rest: 90,
      exercises: [['Incline Dumbbell Press', 4, 10], ['Pull-ups', 4, 8], ['Dips', 3, 10], ['Bicep Curl', 3, 12]],
    },
    FRIDAY: {
      name: 'Lower Volume',
      rest: 120,
      exercises: [['Deadlift', 3, 5], ['Lunges', 3, 10], ['Calf Raise', 4, 15]],
    },
  },
  MAINTAIN_WEIGHT: {
    MONDAY: {
      name: 'Full Body A',
      rest: 60,
      exercises: [['Squat', 3, 10], ['Bench Press', 3, 10], ['Barbell Row', 3, 10], ['Plank', 3, 30]],
    },
    WEDNESDAY: {
      name: 'Full Body B',
      rest: 60,
      exercises: [['Deadlift', 3, 8], ['Shoulder Press', 3, 10], ['Pull-ups', 3, 8], ['Lunges', 3, 10]],
    },
    FRIDAY: {
      name: 'Full Body C',
      rest: 60,
      exercises: [['Goblet Squat', 3, 12], ['Push-ups', 3, 15], ['Dumbbell Row', 3, 12], ['Jumping Jacks', 3, 30]],
    },
  },
}

function toExercise([name, sets, reps]: TemplateExercise, restSeconds: number): Exercise {
  return { name, restSeconds, sets: Array.from({ length: sets }, () => ({ reps, weightLbs: 0 })) }
}

// builds a fresh plan for the goal, new objects every time so editing it never changes the template
export function createPlanForGoal(goal: FitnessGoal): WorkoutPlan {
  const days: WorkoutPlan['days'] = {}
  for (const [day, template] of Object.entries(TEMPLATES[goal]) as [Day, TemplateDay][]) {
    days[day] = { name: template.name, exercises: template.exercises.map((exercise) => toExercise(exercise, template.rest)) }
  }
  return { days }
}

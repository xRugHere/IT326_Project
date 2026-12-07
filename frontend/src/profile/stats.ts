import { DAYS, dayOf, todayIso } from '../workouts/types'
import type { WorkoutLog, WorkoutPlan } from '../workouts/types'

export type WorkoutStats = {
  totalWorkouts: number
  workoutsThisWeek: number
  currentStreak: number
  longestStreak: number
  totalSets: number
  totalReps: number
  totalWeightLbs: number
  favoriteExercise: string | null
  heaviestLift: { exercise: string; weightLbs: number } | null
  plannedDaysPerWeek: number
}

// moves a date like "2026-12-03" by some number of days (local time)
function shiftDate(isoDate: string, days: number): string {
  const [year, month, day] = isoDate.split('-').map(Number)
  const date = new Date(year, month - 1, day + days)
  const mm = String(date.getMonth() + 1).padStart(2, '0')
  const dd = String(date.getDate()).padStart(2, '0')
  return `${date.getFullYear()}-${mm}-${dd}`
}

// days in a row with a workout ending today, or yesterday so the streak doesn't reset before you work out today
function currentStreak(dates: Set<string>, today: string): number {
  let day = dates.has(today) ? today : shiftDate(today, -1)
  let streak = 0
  while (dates.has(day)) {
    streak++
    day = shiftDate(day, -1)
  }
  return streak
}

function longestStreak(sortedDates: string[]): number {
  let longest = 0
  let run = 0
  sortedDates.forEach((date, i) => {
    run = i > 0 && shiftDate(sortedDates[i - 1], 1) === date ? run + 1 : 1
    longest = Math.max(longest, run)
  })
  return longest
}

export function workoutStats(logs: Record<string, WorkoutLog>, plan: WorkoutPlan): WorkoutStats {
  const all = Object.values(logs)
  const today = todayIso()
  const monday = shiftDate(today, -DAYS.indexOf(dayOf(today)))
  const sortedDates = all.map((log) => log.date).sort()

  let totalSets = 0
  let totalReps = 0
  let totalWeightLbs = 0
  let heaviestLift: WorkoutStats['heaviestLift'] = null
  const exerciseCounts = new Map<string, { name: string; count: number }>()

  for (const log of all) {
    for (const exercise of log.workout.exercises) {
      const key = exercise.name.trim().toLowerCase()
      const entry = exerciseCounts.get(key) ?? { name: exercise.name.trim(), count: 0 }
      entry.count++
      exerciseCounts.set(key, entry)

      for (const set of exercise.sets) {
        totalSets++
        totalReps += set.reps
        totalWeightLbs += set.reps * set.weightLbs
        if (!heaviestLift || set.weightLbs > heaviestLift.weightLbs) {
          heaviestLift = { exercise: exercise.name.trim(), weightLbs: set.weightLbs }
        }
      }
    }
  }

  let favoriteExercise: string | null = null
  let mostTimes = 0
  for (const { name, count } of exerciseCounts.values()) {
    if (count > mostTimes) {
      favoriteExercise = name
      mostTimes = count
    }
  }

  return {
    totalWorkouts: all.length,
    workoutsThisWeek: sortedDates.filter((date) => date >= monday && date <= today).length,
    currentStreak: currentStreak(new Set(sortedDates), today),
    longestStreak: longestStreak(sortedDates),
    totalSets,
    totalReps,
    totalWeightLbs: Math.round(totalWeightLbs),
    favoriteExercise,
    heaviestLift: heaviestLift && heaviestLift.weightLbs > 0 ? heaviestLift : null,
    plannedDaysPerWeek: Object.keys(plan.days).length,
  }
}

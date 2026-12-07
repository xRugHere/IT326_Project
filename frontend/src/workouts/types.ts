// Mirrors the back-end models in com.bitfit.model so the same JSON works once the API is wired up.

export const DAYS = ['MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY', 'SATURDAY', 'SUNDAY'] as const
export type Day = (typeof DAYS)[number]

export type ExerciseSet = {
  reps: number
  weightLbs: number
}

export type Exercise = {
  name: string
  sets: ExerciseSet[]
  // rest between sets, optional so workouts saved before this was added still load
  restSeconds?: number
}

export type Workout = {
  name: string
  exercises: Exercise[]
}

/** Repeats every week. A day missing from `days` is a rest day. */
export type WorkoutPlan = {
  days: Partial<Record<Day, Workout>>
}

export type WorkoutLog = {
  date: string // "2026-11-09"
  dayOfWeek: Day
  workout: Workout
  completedAt: number
}

// same values as the FitnessGoal enum on the back end
export const GOALS = ['LOSE_WEIGHT', 'GAIN_WEIGHT', 'MAINTAIN_WEIGHT', 'BUILD_MUSCLE'] as const
export type FitnessGoal = (typeof GOALS)[number]

export const GOAL_INFO: Record<FitnessGoal, { label: string; description: string }> = {
  LOSE_WEIGHT: { label: 'LOSE WEIGHT', description: 'Burn fat with more cardio and higher reps' },
  GAIN_WEIGHT: { label: 'GAIN WEIGHT', description: 'Put on size with heavier lifts and more food' },
  MAINTAIN_WEIGHT: { label: 'MAINTAIN WEIGHT', description: 'Stay where you are and keep a steady routine' },
  BUILD_MUSCLE: { label: 'BUILD MUSCLE', description: 'Get stronger with focused strength training' },
}

// the goal picked for each week (SRS 3.1.24), keyed by that week's monday, e.g. { "2026-11-30": "BUILD_MUSCLE" }
export type WeeklyGoals = Record<string, FitnessGoal>

/** Today's date as "YYYY-MM-DD" in the user's own time zone. */
export function todayIso(): string {
  const now = new Date()
  const month = String(now.getMonth() + 1).padStart(2, '0')
  const day = String(now.getDate()).padStart(2, '0')
  return `${now.getFullYear()}-${month}-${day}`
}

export function dayOf(isoDate: string): Day {
  const [year, month, day] = isoDate.split('-').map(Number)
  const jsDay = new Date(year, month - 1, day).getDay() // 0 = Sunday
  return DAYS[(jsDay + 6) % 7]
}

export function dayLabel(day: Day): string {
  return day.slice(0, 3)
}

// "2026-12-06" + 7 -> "2026-12-13"
export function addDays(isoDate: string, days: number): string {
  const [year, month, day] = isoDate.split('-').map(Number)
  const date = new Date(year, month - 1, day + days)
  const mm = String(date.getMonth() + 1).padStart(2, '0')
  const dd = String(date.getDate()).padStart(2, '0')
  return `${date.getFullYear()}-${mm}-${dd}`
}

// whole days from one date to another, negative if "to" already passed
export function daysBetween(from: string, to: string): number {
  const [y1, m1, d1] = from.split('-').map(Number)
  const [y2, m2, d2] = to.split('-').map(Number)
  // using UTC so daylight savings doesn't throw the count off by an hour
  return Math.round((Date.UTC(y2, m2 - 1, d2) - Date.UTC(y1, m1 - 1, d1)) / 86400000)
}

// monday of the week a date is in, weeks go monday to sunday like the week grid
export function weekStart(isoDate: string): string {
  return addDays(isoDate, -DAYS.indexOf(dayOf(isoDate)))
}

const MONTHS = ['JAN', 'FEB', 'MAR', 'APR', 'MAY', 'JUN', 'JUL', 'AUG', 'SEP', 'OCT', 'NOV', 'DEC']

// "2026-11-30" -> "NOV 30"
export function shortDate(isoDate: string): string {
  const [, month, day] = isoDate.split('-').map(Number)
  return `${MONTHS[month - 1]} ${day}`
}

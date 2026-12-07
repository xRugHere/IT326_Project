import { useEffect, useState } from 'react'
import { onAuthStateChanged } from 'firebase/auth'
import { auth } from '../firebase'
import { dayOf, todayIso, weekStart } from './types'
import type { Day, FitnessGoal, WeeklyGoals, Workout, WorkoutLog, WorkoutPlan } from './types'

// TODO: swap localStorage for the back end (GET /api/plans/me, PUT/DELETE /api/plans/me/workouts/{day},
// POST/GET /api/workout-logs, and something for the goal) once it runs. Components only use this hook, so nothing else changes.

const PLAN_KEY = 'bitfit.workoutPlan'
const LOGS_KEY = 'bitfit.workoutLogs'
const GOALS_KEY = 'bitfit.weeklyGoals'

function load<T>(key: string, fallback: T): T {
  try {
    const saved = localStorage.getItem(key)
    return saved ? (JSON.parse(saved) as T) : fallback
  } catch {
    return fallback
  }
}

function store(key: string, value: unknown) {
  try {
    localStorage.setItem(key, JSON.stringify(value))
  } catch {
    // Storage can be blocked (private windows); the data just won't survive a refresh.
  }
}

export function useWeeklyPlan() {
  const [plan, setPlan] = useState<WorkoutPlan>(() => load(PLAN_KEY, { days: {} }))
  const [logs, setLogs] = useState<Record<string, WorkoutLog>>(() => load(LOGS_KEY, {}))

  useEffect(() => store(PLAN_KEY, plan), [plan])
  useEffect(() => store(LOGS_KEY, logs), [logs])

  // goals are saved per account so two people on the same computer don't share one,
  // "guest" is used when nobody is signed in
  const [uid, setUid] = useState<string | null>(auth.currentUser?.uid ?? null)

  useEffect(() => onAuthStateChanged(auth, (user) => setUid(user?.uid ?? null)), [])

  const goalsKey = `${GOALS_KEY}.${uid ?? 'guest'}`

  // kept separate from the plan so plan and logs keep the same shape the profile stats use.
  // the key is kept with the goals so switching accounts never saves one user's goals under another
  const [savedGoals, setSavedGoals] = useState(() => ({ key: goalsKey, goals: load<WeeklyGoals>(goalsKey, {}) }))

  if (savedGoals.key !== goalsKey) {
    // someone signed in or out, load their goals instead
    setSavedGoals({ key: goalsKey, goals: load<WeeklyGoals>(goalsKey, {}) })
  }

  useEffect(() => store(savedGoals.key, savedGoals.goals), [savedGoals])

  const goalHistory = savedGoals.goals
  const thisWeek = weekStart(todayIso())
  const goal = goalHistory[thisWeek] ?? null

  // most recent goal from an earlier week, used to pre-pick the goal when a new week starts
  const lastGoal =
    Object.keys(goalHistory)
      .filter((week) => week < thisWeek)
      .sort()
      .map((week) => goalHistory[week])
      .pop() ?? null

  // only changes this week, past weeks stay the same for the progress page
  function setGoal(picked: FitnessGoal) {
    setSavedGoals((current) => ({ ...current, goals: { ...current.goals, [thisWeek]: picked } }))
  }

  function setDayWorkout(day: Day, workout: Workout) {
    setPlan((current) => ({ days: { ...current.days, [day]: workout } }))
  }

  // swaps the whole week at once, used by Create Workout Plan
  function replacePlan(next: WorkoutPlan) {
    setPlan(next)
  }

  function clearDay(day: Day) {
    setPlan((current) => {
      const days = { ...current.days }
      delete days[day]
      return { days }
    })
  }

  /** One log per date; saving the same date again replaces it. */
  function saveLog(date: string, workout: Workout) {
    setLogs((current) => ({
      ...current,
      [date]: { date, dayOfWeek: dayOf(date), workout, completedAt: Date.now() },
    }))
  }

  /** The most recent logs, newest first. */
  function latestLogs(count: number): WorkoutLog[] {
    return Object.values(logs)
      .sort((a, b) => b.date.localeCompare(a.date))
      .slice(0, count)
  }

  return { plan, logs, goal, lastGoal, goalHistory, setDayWorkout, replacePlan, clearDay, saveLog, latestLogs, setGoal }
}

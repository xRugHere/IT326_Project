import { useEffect, useState } from 'react'
import { onAuthStateChanged } from 'firebase/auth'
import { api, hasBackend, problemsFrom } from '../api'
import { auth } from '../firebase'
import { dayOf, todayIso, weekStart } from './types'
import type { Day, FitnessGoal, WeeklyGoals, Workout, WorkoutLog, WorkoutPlan } from './types'

// when there's a backend and someone is signed in, everything is saved to their account through
// /api/plans/me and /api/workout-logs. otherwise (no VITE_API_URL, or skipped login) it stays in
// localStorage like before. components only use this hook, so they work the same either way

const PLAN_KEY = 'bitfit.workoutPlan'
const LOGS_KEY = 'bitfit.workoutLogs'
const GOALS_KEY = 'bitfit.weeklyGoals'

// the parts of GET /api/plans/me this hook uses
type PlanResponse = { workoutPlan: { days: WorkoutPlan['days'] | null; goalsByWeek: WeeklyGoals | null } }

// one user's data from the backend, uid is kept so it never shows after a different user signs in
type Saved = { uid: string; plan: WorkoutPlan; logs: Record<string, WorkoutLog>; goals: WeeklyGoals }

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
  const [localPlan, setLocalPlan] = useState<WorkoutPlan>(() => load(PLAN_KEY, { days: {} }))
  const [localLogs, setLocalLogs] = useState<Record<string, WorkoutLog>>(() => load(LOGS_KEY, {}))

  useEffect(() => store(PLAN_KEY, localPlan), [localPlan])
  useEffect(() => store(LOGS_KEY, localLogs), [localLogs])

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

  const online = hasBackend && uid !== null
  const [saved, setSaved] = useState<Saved | null>(null)
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState('')
  // bumped after a failed save so the screen goes back to what the backend really has
  const [reloads, setReloads] = useState(0)

  useEffect(() => {
    if (!online || !uid) return
    let cancelled = false
    setLoading(true)
    Promise.all([
      api<PlanResponse>('/api/plans/me'),
      api<WorkoutLog[]>(`/api/workout-logs?from=2000-01-01&to=${todayIso()}`),
    ])
      .then(([response, savedLogs]) => {
        if (cancelled) return
        setSaved({
          uid,
          plan: { days: response.workoutPlan.days ?? {} },
          logs: Object.fromEntries(savedLogs.map((log) => [log.date, log])),
          goals: response.workoutPlan.goalsByWeek ?? {},
        })
      })
      .catch((failed) => {
        if (!cancelled) setError(problemsFrom(failed).join(' '))
      })
      .finally(() => {
        if (!cancelled) setLoading(false)
      })
    return () => {
      cancelled = true
    }
  }, [online, uid, reloads])

  const mine = online && saved?.uid === uid ? saved : null
  const plan = online ? (mine?.plan ?? { days: {} }) : localPlan
  const logs = online ? (mine?.logs ?? {}) : localLogs
  const goalHistory = online ? (mine?.goals ?? {}) : savedGoals.goals

  const thisWeek = weekStart(todayIso())
  const goal = goalHistory[thisWeek] ?? null

  // most recent goal from an earlier week, used to pre-pick the goal when a new week starts
  const lastGoal =
    Object.keys(goalHistory)
      .filter((week) => week < thisWeek)
      .sort()
      .map((week) => goalHistory[week])
      .pop() ?? null

  // changes the screen right away, the backend's answer then replaces it
  function change(update: (current: Saved) => Saved) {
    setSaved((current) => (current ? update(current) : current))
  }

  function failed(problem: unknown) {
    setError(problemsFrom(problem).join(' '))
    setReloads((n) => n + 1)
  }

  // every plan endpoint sends the whole plan back, so that becomes what's shown
  function sendPlan(path: string, method: 'PUT' | 'POST' | 'DELETE', body?: unknown) {
    setError('')
    api<PlanResponse>(path, { method, body })
      .then((response) =>
        change((current) => ({
          ...current,
          plan: { days: response.workoutPlan.days ?? {} },
          goals: response.workoutPlan.goalsByWeek ?? {},
        })),
      )
      .catch(failed)
  }

  // only changes this week, past weeks stay the same for the progress page
  function setGoal(picked: FitnessGoal) {
    if (online) {
      change((current) => ({ ...current, goals: { ...current.goals, [thisWeek]: picked } }))
      sendPlan('/api/plans/me/goal', 'PUT', { goal: picked, date: todayIso() })
      return
    }
    setSavedGoals((current) => ({ ...current, goals: { ...current.goals, [thisWeek]: picked } }))
  }

  function setDayWorkout(day: Day, workout: Workout) {
    if (online) {
      change((current) => ({ ...current, plan: { days: { ...current.plan.days, [day]: workout } } }))
      sendPlan(`/api/plans/me/workouts/${day}`, 'PUT', workout)
      return
    }
    setLocalPlan((current) => ({ days: { ...current.days, [day]: workout } }))
  }

  // swaps the whole week at once, used by Create Workout Plan.
  // the backend builds the same plan from this week's goal
  function replacePlan(next: WorkoutPlan) {
    if (online) {
      change((current) => ({ ...current, plan: next }))
      sendPlan(`/api/plans/me/create?date=${todayIso()}`, 'POST')
      return
    }
    setLocalPlan(next)
  }

  function clearDay(day: Day) {
    const withoutDay = (current: WorkoutPlan) => {
      const days = { ...current.days }
      delete days[day]
      return { days }
    }
    if (online) {
      change((current) => ({ ...current, plan: withoutDay(current.plan) }))
      sendPlan(`/api/plans/me/workouts/${day}`, 'DELETE')
      return
    }
    setLocalPlan(withoutDay)
  }

  /** One log per date; saving the same date again replaces it. */
  function saveLog(date: string, workout: Workout) {
    const log: WorkoutLog = { date, dayOfWeek: dayOf(date), workout, completedAt: Date.now() }
    if (online) {
      setError('')
      change((current) => ({ ...current, logs: { ...current.logs, [date]: log } }))
      api<WorkoutLog>('/api/workout-logs', { method: 'POST', body: { date, workout } })
        .then((savedLog) => change((current) => ({ ...current, logs: { ...current.logs, [date]: savedLog } })))
        .catch(failed)
      return
    }
    setLocalLogs((current) => ({ ...current, [date]: log }))
  }

  /** The most recent logs, newest first. */
  function latestLogs(count: number): WorkoutLog[] {
    return Object.values(logs)
      .sort((a, b) => b.date.localeCompare(a.date))
      .slice(0, count)
  }

  return {
    plan,
    logs,
    goal,
    lastGoal,
    goalHistory,
    loading,
    error,
    setDayWorkout,
    replacePlan,
    clearDay,
    saveLog,
    latestLogs,
    setGoal,
  }
}

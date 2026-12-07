import { useCallback, useEffect, useMemo, useState } from 'react'
import { api, hasBackend, problemsFrom } from '../api'
import { useProfile } from '../profile/useProfile'
import type { Day } from '../workouts/types'
import { buildView, generateLocal, idsOf } from './mealPlan'
import type { GenerateRequest, MealPlanView, PlanIds } from './mealPlan'
import type { MealType, Recipe } from './types'

// with a backend: GET /api/meal-plan, PUT/DELETE /api/meal-plan/{day}/{meal} for one meal,
// POST /api/meal-plan/generate for a new week (not saved) and PUT /api/meal-plan to keep it.
// without one (no VITE_API_URL): just the recipe ids in the browser, worked out from `recipes`

const PLAN_KEY = 'bitfit.mealPlan'

export type PlanResult = { ok: true } | { ok: false; message: string }

function loadIds(): PlanIds {
  try {
    const saved = localStorage.getItem(PLAN_KEY)
    return saved ? (JSON.parse(saved) as PlanIds) : {}
  } catch {
    return {}
  }
}

function storeIds(ids: PlanIds) {
  try {
    localStorage.setItem(PLAN_KEY, JSON.stringify(ids))
  } catch {
    // storage is full or turned off, it just won't stick after a refresh
  }
}

// recipes = built-ins + mine, only used without a backend
export function useMealPlan(recipes: Recipe[]) {
  const { profile } = useProfile()
  const [backendPlan, setBackendPlan] = useState<MealPlanView | null>(null)
  const [localIds, setLocalIds] = useState<PlanIds>(loadIds)
  const [loading, setLoading] = useState(hasBackend)
  const [error, setError] = useState('')

  const reload = useCallback(async () => {
    if (!hasBackend) return
    try {
      setBackendPlan(await api<MealPlanView>('/api/meal-plan'))
      setError('')
    } catch (failed) {
      setError(problemsFrom(failed).join(' '))
    } finally {
      setLoading(false)
    }
  }, [])

  useEffect(() => {
    reload()
  }, [reload])

  const localPlan = useMemo(() => buildView(localIds, recipes), [localIds, recipes])
  const plan = hasBackend ? backendPlan : localPlan

  function saveLocal(ids: PlanIds) {
    setLocalIds(ids)
    storeIds(ids)
  }

  // runs a backend call that sends the new week back, turns a failure into a message
  async function send(path: string, method: 'PUT' | 'DELETE', body?: unknown): Promise<PlanResult> {
    try {
      setBackendPlan(await api<MealPlanView>(path, { method, body }))
      return { ok: true }
    } catch (failed) {
      return { ok: false, message: problemsFrom(failed).join(' ') }
    }
  }

  async function planMeal(day: Day, meal: MealType, recipeId: string): Promise<PlanResult> {
    if (hasBackend) return send(`/api/meal-plan/${day}/${meal}`, 'PUT', { recipeId })
    saveLocal({ ...localIds, [day]: { ...localIds[day], [meal]: recipeId } })
    return { ok: true }
  }

  async function clearMeal(day: Day, meal: MealType): Promise<PlanResult> {
    if (hasBackend) return send(`/api/meal-plan/${day}/${meal}`, 'DELETE')
    const { [meal]: _removed, ...rest } = localIds[day] ?? {}
    saveLocal({ ...localIds, [day]: rest })
    return { ok: true }
  }

  // a new week to look at first, nothing is saved. throws an ApiError if the backend says no
  async function generate(request: GenerateRequest): Promise<MealPlanView> {
    if (hasBackend) return api<MealPlanView>('/api/meal-plan/generate', { method: 'POST', body: request })
    return generateLocal(recipes, profile, request)
  }

  // swaps the whole week for this one, e.g. after generating
  async function keepPlan(next: MealPlanView): Promise<PlanResult> {
    if (hasBackend) return send('/api/meal-plan', 'PUT', { days: idsOf(next) })
    saveLocal(idsOf(next))
    return { ok: true }
  }

  return { plan, loading, error, reload, planMeal, clearMeal, generate, keepPlan }
}

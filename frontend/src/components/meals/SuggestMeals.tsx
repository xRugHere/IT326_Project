import { useEffect, useRef, useState } from 'react'
import type { FormEvent } from 'react'
import { hasBackend, problemsFrom } from '../../api'
import PixelButton from '../pixel/PixelButton'
import Macros from './Macros'
import { SUGGEST_LIMITS, checkRequest, preferenceSummary } from '../../meals/suggest'
import type { MealSuggestions, SuggestMealsRequest } from '../../meals/suggest'
import { MEAL_TYPES } from '../../meals/types'
import type { MealType, Recipe } from '../../meals/types'
import { useMealSuggestions } from '../../meals/useMealSuggestions'
import { slotLabel } from '../../meals/mealPlan'
import { DAYS, dayLabel } from '../../workouts/types'
import type { Day } from '../../workouts/types'

export type SuggestForm = { request: string; mealType: MealType | null; count: number; maxCalories: string }

// MealsTab keeps this, so looking at a recipe and coming back doesn't lose the results
export type SuggestState = { form: SuggestForm; result: MealSuggestions | null }

export const emptySuggestState = (): SuggestState => ({
  form: { request: '', mealType: null, count: 3, maxCalories: '' },
  result: null,
})

type SuggestMealsProps = {
  recipes: Recipe[] // built-ins and the user's own, the same ones the backend picks from
  state: SuggestState
  onChange: (state: SuggestState) => void
  onBack: () => void
  onView: (recipe: Recipe) => void
  onCopy: (recipe: Recipe) => void
  // puts the recipe on the meal plan, sends back a message if it didn't work
  onAddToPlan: (recipe: Recipe, day: Day, meal: MealType) => Promise<string | undefined>
  // opened from an empty spot on the meal plan, so every card adds straight to it
  target?: { day: Day; meal: MealType }
}

function SuggestMeals({ recipes, state, onChange, onBack, onView, onCopy, onAddToPlan, target }: SuggestMealsProps) {
  const { preferences, suggest } = useMealSuggestions(recipes)
  const [loading, setLoading] = useState(false)
  const [problems, setProblems] = useState<string[]>([])
  const [picking, setPicking] = useState<string | null>(null) // recipe whose day picker is open
  const [status, setStatus] = useState('')
  const [adding, setAdding] = useState(false)
  const { form, result } = state

  const setForm = (change: Partial<SuggestForm>) => onChange({ ...state, form: { ...form, ...change } })

  const summary = preferenceSummary(preferences)

  async function addToPlan(recipe: Recipe, day: Day, meal: MealType) {
    if (adding) return
    setAdding(true)
    const failed = await onAddToPlan(recipe, day, meal)
    setAdding(false)
    setPicking(null)
    setStatus(failed ?? `Added ${recipe.name} to ${slotLabel(day, meal)}.`)
  }

  async function handleSubmit(e?: FormEvent) {
    e?.preventDefault()
    setStatus('')
    const request: SuggestMealsRequest = {
      request: form.request.trim(),
      mealType: form.mealType,
      count: form.count,
      maxCalories: form.maxCalories.trim() === '' ? null : Number(form.maxCalories),
    }
    const found = checkRequest(request)
    setProblems(found)
    if (found.length) return

    setLoading(true)
    try {
      onChange({ form, result: await suggest(request) })
    } catch (failed) {
      setProblems(problemsFrom(failed))
    } finally {
      setLoading(false)
    }
  }

  // opened from an empty spot on the plan: show some picks right away (not again when coming back from a
  // recipe, the results are still there). the ref stops it running twice in dev
  const autoRan = useRef(false)
  useEffect(() => {
    if (target && !result && !autoRan.current) {
      autoRan.current = true
      handleSubmit()
    }
  }, [])

  return (
    <div className="recipe-builder suggest-meals">
      <div className="workouts-toolbar">
        <h2>{target ? `PICK ${slotLabel(target.day, target.meal).toUpperCase()}` : 'SUGGEST MEALS'}</h2>
        <PixelButton label="BACK" onClick={onBack} />
      </div>

      <form className="suggest-form" onSubmit={handleSubmit} noValidate>
        <label className="px-field">
          WHAT ARE YOU IN THE MOOD FOR?
          <input
            className="px-input"
            value={form.request}
            placeholder="e.g. high protein, something with chicken"
            maxLength={SUGGEST_LIMITS.requestLength}
            onChange={(e) => setForm({ request: e.target.value })}
          />
        </label>

        <div className="px-field">
          MEAL
          <div className="toggle-row" role="group" aria-label="Meal">
            {[null, ...MEAL_TYPES].map((type) => (
              <PixelButton
                key={type ?? 'any'}
                label={type ? type.toUpperCase() : 'ANY'}
                variant={form.mealType === type ? 'accent' : 'idle'}
                active={form.mealType === type}
                onClick={() => setForm({ mealType: type })}
              />
            ))}
          </div>
        </div>

        <div className="recipe-builder-row">
          <div className="px-field">
            HOW MANY
            <div className="toggle-row" role="group" aria-label="How many">
              {[1, 2, 3, 4, 5].map((n) => (
                <PixelButton
                  key={n}
                  label={String(n)}
                  variant={form.count === n ? 'accent' : 'idle'}
                  active={form.count === n}
                  onClick={() => setForm({ count: n })}
                />
              ))}
            </div>
          </div>
          <label className="px-field recipe-number">
            MAX CAL
            <input
              className="px-input"
              type="number"
              inputMode="numeric"
              min={SUGGEST_LIMITS.minCalories}
              max={SUGGEST_LIMITS.maxCalories}
              placeholder="any"
              value={form.maxCalories}
              onChange={(e) => setForm({ maxCalories: e.target.value })}
            />
          </label>
        </div>

        <p className="recipe-muted">
          {summary.length > 0
            ? `FROM YOUR PROFILE: ${summary.join(' · ')}`
            : 'No food preferences on your profile yet. Add allergies and favorites on the Profile tab so suggestions fit you.'}
        </p>

        {problems.length > 0 && (
          <ul className="px-error workout-problems">
            {problems.map((problem) => (
              <li key={problem}>{problem}</li>
            ))}
          </ul>
        )}

        <div className="workout-actions">
          <PixelButton type="submit" label={loading ? 'THINKING...' : 'SUGGEST'} variant="primary" />
        </div>
      </form>

      {result && (
        <section className="suggest-results">
          <h2>{result.pickedByAi ? 'PICKED FOR YOU' : 'TOP MATCHES'}</h2>
          {!result.pickedByAi && (
            <p className="recipe-muted">
              {hasBackend
                ? "AI picks aren't available right now, so these are your best matches."
                : 'AI picks turn on once the backend is running. For now these are your best matches.'}
            </p>
          )}

          {status && <p role="status">{status}</p>}

          {result.suggestions.length === 0 ? (
            <p>Nothing fits your preferences. Try another meal type or a higher calorie limit.</p>
          ) : (
            <ul className="recipe-grid">
              {result.suggestions.map(({ recipe: { recipe, perServing }, reason }) => (
                <li key={recipe.recipeId} className="recipe-card">
                  <strong>{recipe.name}</strong>
                  <small className="recipe-muted">
                    {recipe.mealType.toUpperCase()}
                    {recipe.minutes > 0 && ` · ${recipe.minutes} MIN`}
                    {recipe.ownerAccountId !== null && ' · YOURS'}
                  </small>
                  <small>
                    <Macros nutrition={perServing} compact />
                  </small>
                  {reason && <p className="suggest-reason">"{reason}"</p>}
                  {picking === recipe.recipeId && (
                    <div className="px-field">
                      <small>ADD TO WHICH DAY? (AS {recipe.mealType.toUpperCase()})</small>
                      <div className="toggle-row" role="group" aria-label="Day">
                        {DAYS.map((day) => (
                          <PixelButton key={day} label={dayLabel(day)} onClick={() => addToPlan(recipe, day, recipe.mealType)} />
                        ))}
                      </div>
                    </div>
                  )}
                  <div className="friend-actions">
                    {target ? (
                      <PixelButton
                        label={adding ? 'ADDING...' : 'ADD TO PLAN'}
                        variant="primary"
                        onClick={() => addToPlan(recipe, target.day, target.meal)}
                      />
                    ) : picking === recipe.recipeId ? (
                      <PixelButton label="NEVER MIND" onClick={() => setPicking(null)} />
                    ) : (
                      <PixelButton label="ADD TO PLAN" variant="primary" onClick={() => setPicking(recipe.recipeId)} />
                    )}
                    <PixelButton label="VIEW" onClick={() => onView(recipe)} />
                    {recipe.ownerAccountId === null && <PixelButton label="COPY" onClick={() => onCopy(recipe)} />}
                  </div>
                </li>
              ))}
            </ul>
          )}
        </section>
      )}
    </div>
  )
}

export default SuggestMeals

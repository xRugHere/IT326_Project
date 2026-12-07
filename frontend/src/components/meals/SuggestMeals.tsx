import { useState } from 'react'
import type { FormEvent } from 'react'
import { hasBackend, problemsFrom } from '../../api'
import PixelButton from '../pixel/PixelButton'
import Macros from './Macros'
import { SUGGEST_LIMITS, checkRequest } from '../../meals/suggest'
import type { MealSuggestions, SuggestMealsRequest } from '../../meals/suggest'
import { MEAL_TYPES } from '../../meals/types'
import type { MealType, Recipe } from '../../meals/types'
import { useMealSuggestions } from '../../meals/useMealSuggestions'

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
}

function SuggestMeals({ recipes, state, onChange, onBack, onView, onCopy }: SuggestMealsProps) {
  const { preferences, suggest } = useMealSuggestions(recipes)
  const [loading, setLoading] = useState(false)
  const [problems, setProblems] = useState<string[]>([])
  const { form, result } = state

  const setForm = (change: Partial<SuggestForm>) => onChange({ ...state, form: { ...form, ...change } })

  // what the profile says, so it's clear why some recipes never show up
  const avoiding = [...preferences.allergies, ...preferences.dislikedFoods]
  const summary = [
    avoiding.length > 0 && `AVOIDING ${avoiding.join(', ')}`,
    preferences.dietaryRestrictions.length > 0 && `DIET: ${preferences.dietaryRestrictions.join(', ')}`,
    preferences.favoriteFoods.length > 0 && `FAVORITES: ${preferences.favoriteFoods.join(', ')}`,
  ].filter(Boolean)

  async function handleSubmit(e: FormEvent) {
    e.preventDefault()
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

  return (
    <div className="recipe-builder suggest-meals">
      <div className="workouts-toolbar">
        <h2>SUGGEST MEALS</h2>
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
                  <div className="friend-actions">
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

import { useState } from 'react'
import type { FormEvent } from 'react'
import { hasBackend, problemsFrom } from '../../api'
import PixelButton from '../pixel/PixelButton'
import MealWeek from './MealWeek'
import { SUGGEST_LIMITS, preferenceSummary } from '../../meals/suggest'
import type { FoodPreferences } from '../../meals/suggest'
import { checkGenerate, isEmptyPlan } from '../../meals/mealPlan'
import type { GenerateRequest, MealPlanView } from '../../meals/mealPlan'
import type { PlanResult } from '../../meals/useMealPlan'
import type { Day } from '../../workouts/types'

type GenerateMealPlanProps = {
  current: MealPlanView | null // so it can warn that keeping the new one replaces it
  preferences: FoodPreferences
  today: Day
  generate: (request: GenerateRequest) => Promise<MealPlanView>
  keepPlan: (plan: MealPlanView) => Promise<PlanResult>
  onDone: (message: string) => void
  onBack: () => void
}

// like generating a workout plan: say what you feel like this week, get a whole week to look at,
// then keep it or try again. nothing changes until USE THIS PLAN
function GenerateMealPlan({ current, preferences, today, generate, keepPlan, onDone, onBack }: GenerateMealPlanProps) {
  const [request, setRequest] = useState('')
  const [maxCalories, setMaxCalories] = useState('')
  const [includeSnacks, setIncludeSnacks] = useState(false)
  const [preview, setPreview] = useState<MealPlanView | null>(null)
  const [problems, setProblems] = useState<string[]>([])
  const [busy, setBusy] = useState(false)

  const summary = preferenceSummary(preferences)

  async function handleGenerate(e?: FormEvent) {
    e?.preventDefault()
    if (busy) return
    const body: GenerateRequest = {
      request: request.trim(),
      maxCalories: maxCalories.trim() === '' ? null : Number(maxCalories),
      includeSnacks,
    }
    const found = checkGenerate(body)
    setProblems(found)
    if (found.length) return

    setBusy(true)
    try {
      setPreview(await generate(body))
    } catch (failed) {
      setProblems(problemsFrom(failed))
    } finally {
      setBusy(false)
    }
  }

  async function handleKeep() {
    if (!preview || busy) return
    setBusy(true)
    const result = await keepPlan(preview)
    setBusy(false)
    if (result.ok) onDone('Your new meal plan is set for the week.')
    else setProblems([result.message])
  }

  const nothingFit = preview !== null && isEmptyPlan(preview)

  return (
    <div className="recipe-builder">
      <div className="workouts-toolbar">
        <h2>GENERATE MEAL PLAN</h2>
        <PixelButton label="BACK" onClick={onBack} />
      </div>

      <form className="suggest-form" onSubmit={handleGenerate} noValidate>
        <label className="px-field">
          WHAT DO YOU WANT TO EAT THIS WEEK?
          <input
            className="px-input"
            value={request}
            placeholder="e.g. high protein, lots of chicken, quick meals"
            maxLength={SUGGEST_LIMITS.requestLength}
            onChange={(e) => setRequest(e.target.value)}
          />
        </label>

        <div className="recipe-builder-row">
          <label className="px-field recipe-number">
            MAX CAL / MEAL
            <input
              className="px-input"
              type="number"
              inputMode="numeric"
              min={SUGGEST_LIMITS.minCalories}
              max={SUGGEST_LIMITS.maxCalories}
              placeholder="any"
              value={maxCalories}
              onChange={(e) => setMaxCalories(e.target.value)}
            />
          </label>
          <div className="px-field">
            SNACKS
            <div className="toggle-row" role="group" aria-label="Snacks">
              <PixelButton
                label="NO SNACKS"
                variant={includeSnacks ? 'idle' : 'accent'}
                active={!includeSnacks}
                onClick={() => setIncludeSnacks(false)}
              />
              <PixelButton
                label="ADD SNACKS"
                variant={includeSnacks ? 'accent' : 'idle'}
                active={includeSnacks}
                onClick={() => setIncludeSnacks(true)}
              />
            </div>
          </div>
        </div>

        <p className="recipe-muted">
          {summary.length > 0
            ? `FROM YOUR PROFILE: ${summary.join(' · ')}`
            : 'No food preferences on your profile yet. Add allergies and favorites on the Profile tab so the plan fits you.'}
        </p>

        {problems.length > 0 && (
          <ul className="px-error workout-problems">
            {problems.map((problem) => (
              <li key={problem}>{problem}</li>
            ))}
          </ul>
        )}

        {!preview && (
          <div className="workout-actions">
            <PixelButton type="submit" label={busy ? 'PLANNING YOUR WEEK...' : 'GENERATE'} variant="primary" />
          </div>
        )}
      </form>

      {preview && (
        <section className="suggest-results">
          <h2>{preview.pickedByAi ? 'YOUR WEEK, PICKED FOR YOU' : 'YOUR WEEK FROM YOUR TOP MATCHES'}</h2>
          {!preview.pickedByAi && !nothingFit && (
            <p className="recipe-muted">
              {hasBackend
                ? "AI picks aren't available right now, so this week uses your best matches."
                : 'AI picks turn on once the backend is running. For now this week uses your best matches.'}
            </p>
          )}

          {nothingFit ? (
            <p>Nothing fits your preferences. Try a higher calorie limit or a different request.</p>
          ) : (
            <>
              <MealWeek plan={preview} today={today} />
              {!isEmptyPlan(current) && <p className="recipe-muted">Using this plan replaces the meals you have planned now.</p>}
            </>
          )}

          <div className="workout-actions">
            {!nothingFit && <PixelButton label={busy ? 'SAVING...' : 'USE THIS PLAN'} variant="primary" onClick={handleKeep} />}
            <PixelButton label={busy ? 'PLANNING...' : 'TRY AGAIN'} onClick={() => handleGenerate()} />
          </div>
        </section>
      )}
    </div>
  )
}

export default GenerateMealPlan

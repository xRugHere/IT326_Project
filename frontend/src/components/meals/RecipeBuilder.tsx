import { useState } from 'react'
import PixelButton from '../pixel/PixelButton'
import Macros from './Macros'
import { lineItem, newLine, validateDraft } from '../../meals/draft'
import type { DraftLine, RecipeDraft, RecipeFields } from '../../meals/draft'
import { LIMITS, MEAL_TYPES, RECIPE_TAGS, nutritionOf, perServing, unitNames } from '../../meals/types'
import type { FoodItem } from '../../meals/types'
import { findFood, searchFoods } from '../../meals/useRecipes'

type RecipeBuilderProps = {
  title: string
  initial: RecipeDraft
  saveLabel: string
  onSave: (recipe: RecipeFields) => Promise<string | undefined> // resolves to an error message if it couldn't save
  onCancel: () => void
}

function RecipeBuilder({ title, initial, saveLabel, onSave, onCancel }: RecipeBuilderProps) {
  const [draft, setDraft] = useState<RecipeDraft>(initial)
  const [search, setSearch] = useState('')
  const [problems, setProblems] = useState<string[]>([])
  const [saving, setSaving] = useState(false)

  const results = searchFoods(search)

  // live totals only count lines that are filled in right
  const items = draft.lines.map((line) => lineItem(line, findFood))
  const total = nutritionOf(items.filter((item): item is FoodItem => item !== null))
  const servings = Number(draft.servings)
  const each = perServing(total, Number.isInteger(servings) && servings > 0 ? servings : 1)

  function update(change: Partial<RecipeDraft>) {
    setDraft((current) => ({ ...current, ...change }))
  }

  function updateLine(index: number, change: Partial<DraftLine>) {
    update({ lines: draft.lines.map((line, i) => (i === index ? { ...line, ...change } : line)) })
  }

  function toggleTag(tag: string) {
    update({ tags: draft.tags.includes(tag) ? draft.tags.filter((t) => t !== tag) : [...draft.tags, tag] })
  }

  async function handleSave() {
    const result = validateDraft(draft, findFood)
    if (!result.recipe) {
      setProblems(result.problems)
      return
    }
    if (saving) return
    setSaving(true)
    const error = await onSave(result.recipe)
    setSaving(false)
    setProblems(error ? [error] : [])
  }

  return (
    <div className="recipe-builder">
      <h2>{title}</h2>

      <div className="recipe-builder-row">
        <label className="px-field recipe-name">
          RECIPE NAME
          <input
            className="px-input"
            value={draft.name}
            placeholder="e.g. Chicken Rice Bowl"
            maxLength={LIMITS.nameLength}
            onChange={(e) => update({ name: e.target.value })}
          />
        </label>
        <label className="px-field recipe-number">
          SERVINGS
          <input
            className="px-input"
            type="number"
            inputMode="numeric"
            min={1}
            max={LIMITS.servings}
            value={draft.servings}
            onChange={(e) => update({ servings: e.target.value })}
          />
        </label>
        <label className="px-field recipe-number">
          MINUTES
          <input
            className="px-input"
            type="number"
            inputMode="numeric"
            min={0}
            placeholder="0"
            value={draft.minutes}
            onChange={(e) => update({ minutes: e.target.value })}
          />
        </label>
      </div>

      {/* toggle buttons: the picked one stays pushed in */}
      <div className="px-field">
        MEAL
        <div className="toggle-row" role="group" aria-label="Meal">
          {MEAL_TYPES.map((type) => (
            <PixelButton
              key={type}
              label={type.toUpperCase()}
              variant={draft.mealType === type ? 'accent' : 'idle'}
              active={draft.mealType === type}
              onClick={() => update({ mealType: type })}
            />
          ))}
        </div>
      </div>

      <div className="px-field">
        TAGS
        <div className="toggle-row" role="group" aria-label="Tags">
          {RECIPE_TAGS.map((tag) => (
            <PixelButton
              key={tag}
              label={tag.toUpperCase()}
              variant={draft.tags.includes(tag) ? 'accent' : 'idle'}
              active={draft.tags.includes(tag)}
              onClick={() => toggleTag(tag)}
            />
          ))}
        </div>
      </div>

      <fieldset className="exercise-card recipe-ingredients">
        <legend>INGREDIENTS</legend>

        <label className="px-field food-search">
          ADD A FOOD
          <input
            className="px-input"
            value={search}
            placeholder="Search foods, e.g. chicken"
            onChange={(e) => setSearch(e.target.value)}
          />
        </label>

        {search.trim().length >= 2 && results.length === 0 && <p className="recipe-muted">No foods match "{search.trim()}".</p>}
        {results.length > 0 && (
          <ul className="food-results">
            {results.map((food) => (
              <li key={food.foodId}>
                <button
                  type="button"
                  className="food-result"
                  onClick={() => {
                    update({ lines: [...draft.lines, newLine(food)] })
                    setSearch('')
                  }}
                >
                  <span>+ {food.name}</span>
                  <small>{food.caloriesPer100g} CAL / 100G</small>
                </button>
              </li>
            ))}
          </ul>
        )}

        {draft.lines.length === 0 ? (
          <p className="recipe-muted">No ingredients yet. Search for a food above to add it.</p>
        ) : (
          <div className="ingredient-scroll">
            <table className="set-table ingredient-table">
              <thead>
                <tr>
                  <th>FOOD</th>
                  <th>AMOUNT</th>
                  <th>UNIT</th>
                  <th>CAL</th>
                  <th>P</th>
                  <th>C</th>
                  <th>F</th>
                  <th />
                </tr>
              </thead>
              <tbody>
                {draft.lines.map((line, i) => {
                  const food = findFood(line.foodId)
                  const item = items[i]
                  return (
                    <tr key={i}>
                      <td>{food?.name ?? 'Unknown food'}</td>
                      <td>
                        <input
                          className="px-input"
                          type="number"
                          inputMode="decimal"
                          min={0}
                          step="any"
                          aria-label={`${food?.name ?? 'Ingredient'} amount`}
                          value={line.amount}
                          onChange={(e) => updateLine(i, { amount: e.target.value })}
                        />
                      </td>
                      <td>
                        <select
                          className="px-input"
                          aria-label={`${food?.name ?? 'Ingredient'} unit`}
                          value={line.unit}
                          onChange={(e) => updateLine(i, { unit: e.target.value })}
                        >
                          {(food ? unitNames(food) : [line.unit]).map((unit) => (
                            <option key={unit} value={unit}>
                              {unit}
                            </option>
                          ))}
                        </select>
                      </td>
                      {/* dashes until the amount is filled in right */}
                      <td>{item ? item.calories : '-'}</td>
                      <td>{item ? item.protein : '-'}</td>
                      <td>{item ? item.carbs : '-'}</td>
                      <td>{item ? item.fat : '-'}</td>
                      <td>
                        <PixelButton
                          label="X"
                          onClick={() => update({ lines: draft.lines.filter((_, index) => index !== i) })}
                        />
                      </td>
                    </tr>
                  )
                })}
              </tbody>
            </table>
          </div>
        )}
      </fieldset>

      <div className="recipe-totals">
        <p>
          TOTAL: <Macros nutrition={total} />
        </p>
        <p>
          PER SERVING: <Macros nutrition={each} />
        </p>
      </div>

      <fieldset className="exercise-card recipe-steps">
        <legend>STEPS</legend>
        {draft.steps.map((step, i) => (
          <div key={i} className="exercise-header">
            <span className="step-number">{i + 1}.</span>
            <input
              className="px-input"
              aria-label={`Step ${i + 1}`}
              value={step}
              placeholder={i === 0 ? 'e.g. Cook the rice' : ''}
              maxLength={LIMITS.stepLength}
              onChange={(e) => update({ steps: draft.steps.map((s, index) => (index === i ? e.target.value : s)) })}
            />
            <PixelButton label="X" onClick={() => update({ steps: draft.steps.filter((_, index) => index !== i) })} />
          </div>
        ))}
        <PixelButton label="+ ADD STEP" onClick={() => update({ steps: [...draft.steps, ''] })} />
      </fieldset>

      {problems.length > 0 && (
        <ul className="px-error workout-problems">
          {problems.map((problem) => (
            <li key={problem}>{problem}</li>
          ))}
        </ul>
      )}

      <div className="workout-actions">
        <PixelButton label={saving ? 'SAVING...' : saveLabel} variant="primary" onClick={handleSave} />
        <PixelButton label="CANCEL" onClick={onCancel} />
      </div>
    </div>
  )
}

export default RecipeBuilder

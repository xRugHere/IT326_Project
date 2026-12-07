import { useMemo, useState } from 'react'
import PixelButton from '../pixel/PixelButton'
import Macros from './Macros'
import RecipeBuilder from './RecipeBuilder'
import RecipeDetail from './RecipeDetail'
import SuggestMeals, { emptySuggestState } from './SuggestMeals'
import MealWeek from './MealWeek'
import GenerateMealPlan from './GenerateMealPlan'
import type { SuggestState } from './SuggestMeals'
import { emptyDraft, toDraft } from '../../meals/draft'
import type { RecipeDraft } from '../../meals/draft'
import { MEAL_TYPES, nutritionOf, perServing } from '../../meals/types'
import type { MealType, Recipe } from '../../meals/types'
import { useRecipes } from '../../meals/useRecipes'
import { useMealPlan } from '../../meals/useMealPlan'
import { slotLabel } from '../../meals/mealPlan'
import { useProfile } from '../../profile/useProfile'
import { dayOf, todayIso } from '../../workouts/types'
import type { Day } from '../../workouts/types'

// list (meal plan + recipes) -> look at one recipe -> build or edit one. editing has recipeId, new and
// copied recipes don't. a recipe opened from the suggestions goes back to the suggestions.
// suggest with a target was opened from an empty spot on the meal plan
type Target = { day: Day; meal: MealType }
type View =
  | { kind: 'list' }
  | { kind: 'suggest'; target?: Target }
  | { kind: 'generate' }
  | { kind: 'view'; recipeId: string; fromSuggest?: boolean; target?: Target }
  | { kind: 'build'; title: string; draft: RecipeDraft; recipeId?: string }

function MealsTab() {
  const { builtIn, mine, loading, error, saveRecipe, deleteRecipe } = useRecipes()
  const [view, setView] = useState<View>({ kind: 'list' })
  const [filter, setFilter] = useState<MealType | 'all'>('all')
  const [confirmDelete, setConfirmDelete] = useState<string | null>(null)
  const [message, setMessage] = useState('')
  const [suggestState, setSuggestState] = useState<SuggestState>(emptySuggestState)
  const [slotState, setSlotState] = useState<SuggestState>(emptySuggestState) // picking for one spot on the plan
  const [planBusy, setPlanBusy] = useState(false)

  const allRecipes = useMemo(() => [...mine, ...builtIn], [mine, builtIn])
  const mealPlan = useMealPlan(allRecipes)
  const { profile } = useProfile()
  const today = dayOf(todayIso())
  const backToList = (text = '') => {
    setMessage(text)
    setConfirmDelete(null)
    setView({ kind: 'list' })
  }
  const startCopy = (recipe: Recipe) =>
    setView({ kind: 'build', title: 'NEW RECIPE', draft: toDraft(recipe, `${recipe.name} (copy)`.slice(0, 60)) })
  const startEdit = (recipe: Recipe) =>
    setView({ kind: 'build', title: `EDIT ${recipe.name}`, draft: toDraft(recipe), recipeId: recipe.recipeId })
  const remove = async (recipe: Recipe) => {
    const failed = await deleteRecipe(recipe.recipeId)
    backToList(failed ?? `Deleted ${recipe.name}.`)
    if (!failed) mealPlan.reload() // it drops off the plan too
  }

  async function addToPlan(recipe: Recipe, day: Day, meal: MealType, target?: Target) {
    const result = await mealPlan.planMeal(day, meal, recipe.recipeId)
    if (!result.ok) return result.message
    if (target) backToList(`Added ${recipe.name} to ${slotLabel(day, meal)}.`)
    return undefined
  }

  async function removeFromPlan(day: Day, meal: MealType) {
    setPlanBusy(true)
    const result = await mealPlan.clearMeal(day, meal)
    setPlanBusy(false)
    setMessage(result.ok ? `Took ${slotLabel(day, meal)} off the plan.` : result.message)
  }

  // an empty spot on the plan opens the suggestions for that meal
  function pickFor(day: Day, meal: MealType) {
    setMessage('')
    setSlotState({ form: { ...emptySuggestState().form, mealType: meal }, result: null })
    setView({ kind: 'suggest', target: { day, meal } })
  }

  if (view.kind === 'generate') {
    return (
      <GenerateMealPlan
        current={mealPlan.plan}
        preferences={profile}
        today={today}
        generate={mealPlan.generate}
        keepPlan={mealPlan.keepPlan}
        onDone={(text) => backToList(text)}
        onBack={() => backToList()}
      />
    )
  }

  if (view.kind === 'build') {
    return (
      <RecipeBuilder
        title={view.title}
        initial={view.draft}
        saveLabel="SAVE RECIPE"
        onSave={async (fields) => {
          const result = await saveRecipe(fields, view.recipeId)
          if (!result.ok) return result.message
          backToList(`${result.recipe.name} saved to your recipes.`)
          return undefined
        }}
        onCancel={() => backToList()}
      />
    )
  }

  if (view.kind === 'suggest') {
    return (
      <SuggestMeals
        key={view.target ? `${view.target.day}-${view.target.meal}` : 'any'}
        recipes={allRecipes}
        target={view.target}
        onAddToPlan={(recipe, day, meal) => addToPlan(recipe, day, meal, view.target)}
        state={view.target ? slotState : suggestState}
        onChange={view.target ? setSlotState : setSuggestState}
        onBack={() => backToList()}
        onView={(recipe) => setView({ kind: 'view', recipeId: recipe.recipeId, fromSuggest: true, target: view.target })}
        onCopy={startCopy}
      />
    )
  }

  if (view.kind === 'view') {
    const recipe = allRecipes.find((r) => r.recipeId === view.recipeId)
    if (recipe) {
      const isMine = recipe.ownerAccountId !== null
      return (
        <RecipeDetail
          recipe={recipe}
          onBack={() => (view.fromSuggest ? setView({ kind: 'suggest', target: view.target }) : backToList())}
          onEdit={isMine ? () => startEdit(recipe) : undefined}
          onCopy={isMine ? undefined : () => startCopy(recipe)}
          onDelete={isMine ? () => remove(recipe) : undefined}
        />
      )
    }
  }

  const show = (recipes: Recipe[]) => (filter === 'all' ? recipes : recipes.filter((r) => r.mealType === filter))

  function recipeCards(recipes: Recipe[], empty: string) {
    if (recipes.length === 0) return <p className="recipe-muted">{empty}</p>
    return (
      <ul className="recipe-grid">
        {recipes.map((recipe) => {
          const isMine = recipe.ownerAccountId !== null
          return (
            <li key={recipe.recipeId} className="recipe-card">
              <strong>{recipe.name}</strong>
              <small className="recipe-muted">
                {recipe.mealType.toUpperCase()}
                {recipe.minutes > 0 && ` · ${recipe.minutes} MIN`}
                {recipe.servings > 1 && ` · ${recipe.servings} SERVINGS`}
              </small>
              <small>
                <Macros nutrition={perServing(nutritionOf(recipe.ingredients), recipe.servings)} compact />
              </small>
              <div className="friend-actions">
                {/* delete asks first, there's no undo */}
                {confirmDelete === recipe.recipeId ? (
                  <>
                    <PixelButton label="DELETE IT" variant="danger" onClick={() => remove(recipe)} />
                    <PixelButton label="KEEP" onClick={() => setConfirmDelete(null)} />
                  </>
                ) : (
                  <>
                    <PixelButton
                      label="VIEW"
                      onClick={() => {
                        setMessage('')
                        setView({ kind: 'view', recipeId: recipe.recipeId })
                      }}
                    />
                    {isMine ? (
                      <>
                        <PixelButton label="EDIT" onClick={() => startEdit(recipe)} />
                        <PixelButton label="DELETE" variant="danger" onClick={() => setConfirmDelete(recipe.recipeId)} />
                      </>
                    ) : (
                      <PixelButton label="COPY" onClick={() => startCopy(recipe)} />
                    )}
                  </>
                )}
              </div>
            </li>
          )
        })}
      </ul>
    )
  }

  return (
    <div className="meals-tab">
      <section>
        <div className="workouts-toolbar">
          <h2>THIS WEEK'S MEALS</h2>
          <PixelButton
            label="GENERATE MEAL PLAN"
            variant="accent"
            onClick={() => {
              setMessage('')
              setView({ kind: 'generate' })
            }}
          />
        </div>
        {message && <p role="status">{message}</p>}
        {mealPlan.loading && <p className="recipe-muted">LOADING YOUR MEAL PLAN...</p>}
        {mealPlan.error && <p className="px-error">{mealPlan.error}</p>}
        {mealPlan.plan && (
          <MealWeek
            plan={mealPlan.plan}
            today={today}
            busy={planBusy}
            onAdd={pickFor}
            onRemove={removeFromPlan}
            onView={(recipe) => {
              setMessage('')
              setView({ kind: 'view', recipeId: recipe.recipeId })
            }}
          />
        )}
      </section>

      <div className="workouts-toolbar">
        <h2>RECIPES</h2>
        <div className="toolbar-buttons">
          <PixelButton
            label="SUGGEST MEALS"
            variant="accent"
            onClick={() => {
              setMessage('')
              setView({ kind: 'suggest' })
            }}
          />
          <PixelButton
            label="+ NEW RECIPE"
            variant="accent"
            onClick={() => {
              setMessage('')
              setView({ kind: 'build', title: 'NEW RECIPE', draft: emptyDraft() })
            }}
          />
        </div>
      </div>

      <div className="toggle-row" role="group" aria-label="Show">
        {(['all', ...MEAL_TYPES] as const).map((type) => (
          <PixelButton
            key={type}
            label={type.toUpperCase()}
            variant={filter === type ? 'accent' : 'idle'}
            active={filter === type}
            onClick={() => setFilter(type)}
          />
        ))}
      </div>

      {loading && <p className="recipe-muted">LOADING YOUR RECIPES...</p>}
      {error && <p className="px-error">{error}</p>}

      <section>
        <h2>MY RECIPES ({mine.length})</h2>
        {recipeCards(show(mine), mine.length === 0 ? 'No recipes yet. Make one, or copy a built-in one below.' : 'None of yours match.')}
      </section>

      <section>
        <h2>BUILT-IN RECIPES</h2>
        {recipeCards(show(builtIn), 'None match.')}
      </section>
    </div>
  )
}

export default MealsTab

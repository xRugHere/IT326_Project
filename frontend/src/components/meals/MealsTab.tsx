import { useState } from 'react'
import PixelButton from '../pixel/PixelButton'
import Macros from './Macros'
import RecipeBuilder from './RecipeBuilder'
import RecipeDetail from './RecipeDetail'
import SuggestMeals, { emptySuggestState } from './SuggestMeals'
import type { SuggestState } from './SuggestMeals'
import { emptyDraft, toDraft } from '../../meals/draft'
import type { RecipeDraft } from '../../meals/draft'
import { MEAL_TYPES, nutritionOf, perServing } from '../../meals/types'
import type { MealType, Recipe } from '../../meals/types'
import { useRecipes } from '../../meals/useRecipes'

// list -> look at one recipe -> build or edit one. editing has recipeId, new and copied recipes don't.
// a recipe opened from the suggestions goes back to the suggestions
type View =
  | { kind: 'list' }
  | { kind: 'suggest' }
  | { kind: 'view'; recipeId: string; fromSuggest?: boolean }
  | { kind: 'build'; title: string; draft: RecipeDraft; recipeId?: string }

function MealsTab() {
  const { builtIn, mine, loading, error, saveRecipe, deleteRecipe } = useRecipes()
  const [view, setView] = useState<View>({ kind: 'list' })
  const [filter, setFilter] = useState<MealType | 'all'>('all')
  const [confirmDelete, setConfirmDelete] = useState<string | null>(null)
  const [message, setMessage] = useState('')
  const [suggestState, setSuggestState] = useState<SuggestState>(emptySuggestState)

  const allRecipes = [...mine, ...builtIn]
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
        recipes={allRecipes}
        state={suggestState}
        onChange={setSuggestState}
        onBack={() => backToList()}
        onView={(recipe) => setView({ kind: 'view', recipeId: recipe.recipeId, fromSuggest: true })}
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
          onBack={() => (view.fromSuggest ? setView({ kind: 'suggest' }) : backToList())}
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

      {message && <p role="status">{message}</p>}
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

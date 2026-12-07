import { useEffect, useState } from 'react'
import { api, hasBackend, problemsFrom } from '../api'
import { BUILT_IN_RECIPES, FOODS } from './data'
import { toFoodItem } from './types'
import type { Food, FoodItem, Recipe } from './types'
import type { RecipeFields } from './draft'
import type { RecipeView } from './suggest'

// with a backend: GET /api/recipes for the lists, POST /api/recipes to create, PUT /api/recipes/{id}
// to edit, DELETE /api/recipes/{id}. without one (no VITE_API_URL): kept in the browser like before.
// food search stays local either way, data.ts is copied from the same foods.json so the ids match
// and searching doesn't need a request every keystroke

const RECIPES_KEY = 'bitfit.recipes'
const MY_ACCOUNT = 'me' // stand in for the account id until accounts come from the backend
const MAX_SEARCH_RESULTS = 8
const MAX_RECIPES = 100 // same as RecipeService

const foodsById = new Map(FOODS.map((food) => [food.foodId, food]))

export const findFood = (foodId: string): Food | undefined => foodsById.get(foodId)

// built-ins with their macros filled in from the foods, same as FoodCatalog on the backend.
// with a backend these show right away and get swapped for the backend's copy once it loads
const builtIn: Recipe[] = BUILT_IN_RECIPES.map((source) => ({
  ...source,
  ownerAccountId: null,
  updatedAt: 0,
  ingredients: source.ingredients
    .map((line) => {
      const food = findFood(line.foodId)
      return food ? toFoodItem(food, line.amount, line.unit) : null
    })
    .filter((item): item is FoodItem => item !== null),
}))

// same as FoodCatalog.searchFoods: every word has to match, names starting with
// the search go first, then shorter names
export function searchFoods(query: string): Food[] {
  const words = query.toLowerCase().trim().split(/\s+/).filter(Boolean)
  if (query.trim().length < 2) return []
  return FOODS.filter((food) => words.every((word) => food.name.toLowerCase().includes(word)))
    .sort((a, b) => {
      const aFirst = a.name.toLowerCase().startsWith(words[0]) ? 0 : 1
      const bFirst = b.name.toLowerCase().startsWith(words[0]) ? 0 : 1
      return aFirst - bFirst || a.name.length - b.name.length
    })
    .slice(0, MAX_SEARCH_RESULTS)
}

function load(): Recipe[] {
  try {
    const saved = localStorage.getItem(RECIPES_KEY)
    return saved ? (JSON.parse(saved) as Recipe[]) : []
  } catch {
    return []
  }
}

function store(value: Recipe[]) {
  try {
    localStorage.setItem(RECIPES_KEY, JSON.stringify(value))
  } catch {
    // storage can be blocked (private windows), the recipes just won't stick after a refresh
  }
}

function newId(): string {
  return typeof crypto !== 'undefined' && 'randomUUID' in crypto ? crypto.randomUUID() : `r-${Date.now()}-${Math.random()}`
}

export type SaveResult = { ok: true; recipe: Recipe } | { ok: false; message: string }

export function useRecipes() {
  const [mine, setMine] = useState<Recipe[]>(hasBackend ? [] : load)
  const [builtInList, setBuiltInList] = useState<Recipe[]>(builtIn)
  const [loading, setLoading] = useState(hasBackend)
  const [error, setError] = useState('')

  useEffect(() => {
    if (!hasBackend) store(mine)
  }, [mine])

  useEffect(() => {
    if (!hasBackend) return
    let cancelled = false
    api<RecipeView[]>('/api/recipes')
      .then((views) => {
        if (cancelled) return
        const recipes = views.map((view) => view.recipe)
        setBuiltInList(recipes.filter((recipe) => recipe.ownerAccountId === null))
        setMine(recipes.filter((recipe) => recipe.ownerAccountId !== null))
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
  }, [])

  // makes a new recipe, or replaces one of mine when recipeId is given
  async function saveRecipe(fields: RecipeFields, recipeId?: string): Promise<SaveResult> {
    if (hasBackend) return saveToBackend(fields, recipeId)
    if (!recipeId && mine.length >= MAX_RECIPES) {
      return { ok: false, message: `You can have at most ${MAX_RECIPES} recipes, delete one first` }
    }
    const recipe: Recipe = { ...fields, recipeId: recipeId ?? newId(), ownerAccountId: MY_ACCOUNT, updatedAt: Date.now() }
    setMine((current) =>
      recipeId ? current.map((r) => (r.recipeId === recipeId ? recipe : r)) : [...current, recipe],
    )
    return { ok: true, recipe }
  }

  // the backend works out the macros itself, so it only gets which food, how much and the unit
  async function saveToBackend(fields: RecipeFields, recipeId?: string): Promise<SaveResult> {
    const body = {
      ...fields,
      ingredients: fields.ingredients.map(({ foodId, amount, unit }) => ({ foodId, amount, unit })),
    }
    try {
      const { recipe } = await api<RecipeView>(recipeId ? `/api/recipes/${recipeId}` : '/api/recipes', {
        method: recipeId ? 'PUT' : 'POST',
        body,
      })
      setMine((current) => (recipeId ? current.map((r) => (r.recipeId === recipeId ? recipe : r)) : [...current, recipe]))
      return { ok: true, recipe }
    } catch (failed) {
      return { ok: false, message: problemsFrom(failed).join(' ') }
    }
  }

  // resolves to an error message if it couldn't delete
  async function deleteRecipe(recipeId: string): Promise<string | undefined> {
    if (hasBackend) {
      try {
        await api(`/api/recipes/${recipeId}`, { method: 'DELETE' })
      } catch (failed) {
        return problemsFrom(failed).join(' ')
      }
    }
    setMine((current) => current.filter((r) => r.recipeId !== recipeId))
    return undefined
  }

  const sortedMine = [...mine].sort((a, b) => a.name.localeCompare(b.name))

  return { builtIn: builtInList, mine: sortedMine, loading, error, saveRecipe, deleteRecipe }
}

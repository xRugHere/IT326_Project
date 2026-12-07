import { useEffect, useState } from 'react'
import { BUILT_IN_RECIPES, FOODS } from './data'
import { toFoodItem } from './types'
import type { Food, FoodItem, Recipe } from './types'
import type { RecipeFields } from './draft'

// TODO: swap localStorage and data.ts for the backend once it runs:
//   GET /api/foods?q=... for searchFoods, GET /api/recipes for the lists,
//   POST /api/recipes to create, PUT /api/recipes/{id} to edit, DELETE /api/recipes/{id}
// components only use this hook so nothing else has to change

const RECIPES_KEY = 'bitfit.recipes'
const MY_ACCOUNT = 'me' // stand in for the account id until accounts come from the backend
const MAX_SEARCH_RESULTS = 8
const MAX_RECIPES = 100 // same as RecipeService

const foodsById = new Map(FOODS.map((food) => [food.foodId, food]))

export const findFood = (foodId: string): Food | undefined => foodsById.get(foodId)

// built-ins with their macros filled in from the foods, same as BuiltInRecipes on the backend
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

// same as InMemoryFoodRepository.search: every word has to match, names starting with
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
  const [mine, setMine] = useState<Recipe[]>(load)

  useEffect(() => store(mine), [mine])

  // makes a new recipe, or replaces one of mine when recipeId is given
  function saveRecipe(fields: RecipeFields, recipeId?: string): SaveResult {
    if (!recipeId && mine.length >= MAX_RECIPES) {
      return { ok: false, message: `You can have at most ${MAX_RECIPES} recipes, delete one first` }
    }
    const recipe: Recipe = { ...fields, recipeId: recipeId ?? newId(), ownerAccountId: MY_ACCOUNT, updatedAt: Date.now() }
    setMine((current) =>
      recipeId ? current.map((r) => (r.recipeId === recipeId ? recipe : r)) : [...current, recipe],
    )
    return { ok: true, recipe }
  }

  function deleteRecipe(recipeId: string) {
    setMine((current) => current.filter((r) => r.recipeId !== recipeId))
  }

  const sortedMine = [...mine].sort((a, b) => a.name.localeCompare(b.name))

  return { builtIn, mine: sortedMine, saveRecipe, deleteRecipe }
}

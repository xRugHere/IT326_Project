import { nutritionOf, perServing, asTag } from './types'
import type { MealType, Nutrition, Recipe } from './types'

// the shapes POST /api/meals/suggestions uses, plus a local copy of what the backend's MealService
// does (minus the llm) for when there's no backend (no VITE_API_URL)

// what the backend's RecipeView sends: the recipe plus its macros added up
export type RecipeView = { recipe: Recipe; perServing: Nutrition; total: Nutrition }

export type MealSuggestion = { recipe: RecipeView; reason: string | null }

// pickedByAi is false when the llm wasn't used, so the screen can say "top matches" instead
export type MealSuggestions = { suggestions: MealSuggestion[]; pickedByAi: boolean }

// same as the backend's SuggestMealsRequest
export type SuggestMealsRequest = {
  request: string
  mealType: MealType | null
  count: number
  maxCalories: number | null
}

// the food preferences off the profile
export type FoodPreferences = {
  allergies: string[]
  dislikedFoods: string[]
  favoriteFoods: string[]
  dietaryRestrictions: string[]
}

// what the profile says, e.g. ["AVOIDING peanuts", "DIET: vegan"], so it's clear why some recipes never show up
export function preferenceSummary(prefs: FoodPreferences): string[] {
  const avoiding = [...prefs.allergies, ...prefs.dislikedFoods]
  return [
    avoiding.length > 0 ? `AVOIDING ${avoiding.join(', ')}` : '',
    prefs.dietaryRestrictions.length > 0 ? `DIET: ${prefs.dietaryRestrictions.join(', ')}` : '',
    prefs.favoriteFoods.length > 0 ? `FAVORITES: ${prefs.favoriteFoods.join(', ')}` : '',
  ].filter(Boolean)
}

// same limits as MealHandler
export const SUGGEST_LIMITS = { requestLength: 200, maxCount: 5, minCalories: 100, maxCalories: 3000 } as const

const SHORTLIST_SIZE = 20
const DIET_TAGS = ['vegetarian', 'vegan', 'gluten-free', 'dairy-free', 'keto']

// same lists as MealService.ALLERGY_GROUPS, "dairy" won't show up word for word in "greek yogurt"
const ALLERGY_GROUPS: Record<string, string[]> = {
  dairy: ['milk', 'cheese', 'yogurt', 'butter', 'cream', 'parmesan', 'whey'],
  lactose: ['milk', 'cheese', 'yogurt', 'butter', 'cream', 'parmesan', 'whey'],
  gluten: ['wheat', 'pasta', 'bread', 'flour', 'granola', 'oats', 'barley', 'rye', 'soy sauce'],
  nuts: ['almond', 'walnut', 'cashew', 'pecan', 'pistachio', 'hazelnut', 'peanut'],
  'tree nuts': ['almond', 'walnut', 'cashew', 'pecan', 'pistachio', 'hazelnut'],
  peanuts: ['peanut'],
  shellfish: ['shrimp', 'crab', 'lobster', 'scallop'],
  fish: ['salmon', 'tuna', 'cod', 'tilapia'],
  eggs: ['egg'],
  soy: ['soy', 'tofu', 'edamame'],
}

const FILLER_WORDS = ['with', 'and', 'the', 'for', 'want', 'something', 'some', 'like', 'that', 'food', 'meal', 'please']

const clean = (items: string[]) => items.map((item) => item.trim().toLowerCase()).filter(Boolean)

// true if the name or any ingredient has the food in it. plays it safe, so "egg" also hits "eggplant"
function mentions(recipe: Recipe, food: string): boolean {
  if (!food) return false
  return (
    recipe.name.toLowerCase().includes(food) ||
    recipe.ingredients.some((item) => item.name.toLowerCase().includes(food))
  )
}

// allergies (expanded), dislikes, and restrictions that aren't diet tags, like "no pork" -> "pork"
export function foodsToAvoid(prefs: FoodPreferences): string[] {
  const avoid: string[] = []
  for (const allergy of clean(prefs.allergies)) avoid.push(...(ALLERGY_GROUPS[allergy] ?? [allergy]))
  avoid.push(...clean(prefs.dislikedFoods))
  for (const restriction of clean(prefs.dietaryRestrictions)) {
    if (!DIET_TAGS.includes(asTag(restriction))) {
      avoid.push(restriction.startsWith('no ') ? restriction.slice(3).trim() : restriction)
    }
  }
  return avoid
}

export function requiredDietTags(prefs: FoodPreferences): string[] {
  return clean(prefs.dietaryRestrictions).map(asTag).filter((tag) => DIET_TAGS.includes(tag))
}

function requestWords(request: string): string[] {
  const words = request.toLowerCase().split(/[^a-z]+/).filter((w) => w.length >= 3 && !FILLER_WORDS.includes(w))
  return [...new Set(words)]
}

// +1 for each word of the request the recipe mentions, +2 for each favorite food in it
function score(recipe: Recipe, words: string[], favorites: string[]): number {
  const tags = recipe.tags.map(asTag)
  let total = 0
  for (const word of words) if (mentions(recipe, word) || tags.some((tag) => tag.includes(word))) total += 1
  for (const favorite of favorites) if (mentions(recipe, favorite)) total += 2
  return total
}

const view = (recipe: Recipe): RecipeView => {
  const total = nutritionOf(recipe.ingredients)
  return { recipe, perServing: perServing(total, recipe.servings), total }
}

// steps 1 and 2 of MealService: everything they can eat, best matches first. with no llm the
// top few of this are the suggestions, same as the backend's FakeLlmClient
export function suggestMeals(recipes: Recipe[], prefs: FoodPreferences, req: SuggestMealsRequest): MealSuggestions {
  const avoid = foodsToAvoid(prefs)
  const required = requiredDietTags(prefs)
  const favorites = clean(prefs.favoriteFoods)
  const words = requestWords(req.request)

  const shortlist = recipes
    .filter((recipe) => !req.mealType || recipe.mealType === req.mealType)
    .filter((recipe) => req.maxCalories === null || view(recipe).perServing.calories <= req.maxCalories)
    .filter((recipe) => !avoid.some((food) => mentions(recipe, food)))
    .filter((recipe) => required.every((tag) => recipe.tags.map(asTag).includes(tag)))
    .map((recipe, index) => ({ recipe, index, score: score(recipe, words, favorites) }))
    .sort((a, b) => b.score - a.score || a.index - b.index) // ties keep their order
    .slice(0, SHORTLIST_SIZE)

  return {
    suggestions: shortlist.slice(0, req.count).map(({ recipe }) => ({ recipe: view(recipe), reason: null })),
    pickedByAi: false,
  }
}

// same checks as MealHandler, every problem at once
export function checkRequest(req: SuggestMealsRequest): string[] {
  const problems: string[] = []
  if (req.request.trim().length > SUGGEST_LIMITS.requestLength) {
    problems.push(`Keep it under ${SUGGEST_LIMITS.requestLength} characters`)
  }
  if (!Number.isInteger(req.count) || req.count < 1 || req.count > SUGGEST_LIMITS.maxCount) {
    problems.push(`Pick 1-${SUGGEST_LIMITS.maxCount} meals`)
  }
  if (
    req.maxCalories !== null &&
    (!Number.isInteger(req.maxCalories) || req.maxCalories < SUGGEST_LIMITS.minCalories || req.maxCalories > SUGGEST_LIMITS.maxCalories)
  ) {
    problems.push(`Max calories must be ${SUGGEST_LIMITS.minCalories}-${SUGGEST_LIMITS.maxCalories}`)
  }
  return problems
}

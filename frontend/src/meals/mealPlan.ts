import { DAYS } from '../workouts/types'
import type { Day } from '../workouts/types'
import { suggestMeals, SUGGEST_LIMITS } from './suggest'
import type { FoodPreferences, RecipeView } from './suggest'
import { MEAL_TYPES, nutritionOf, perServing, round1 } from './types'
import type { MealType, Recipe } from './types'

// the shapes /api/meal-plan uses, plus a local copy of what the backend's MealPlanService does
// (minus the llm) for when there's no backend (no VITE_API_URL)

// one day: whatever's planned for each meal plus that day's totals (one serving of each)
export type DayPlan = {
  meals: Partial<Record<MealType, RecipeView>>
  calories: number
  protein: number
  carbs: number
  fat: number
}

// the whole week, every day is always there even if nothing's planned.
// pickedByAi only matters for a generated plan, so the screen can say "top matches" instead
export type MealPlanView = { days: Record<Day, DayPlan>; pickedByAi: boolean }

// just the recipe ids, what gets saved. { MONDAY: { breakfast: "r001" } }
export type PlanIds = Partial<Record<Day, Partial<Record<MealType, string>>>>

// same as the backend's GenerateRequest
export type GenerateRequest = { request: string; maxCalories: number | null; includeSnacks: boolean }

// the backend asks for this many suggestions per meal and rotates them over the week
const PICKS_PER_MEAL = 7

const recipeView = (recipe: Recipe): RecipeView => {
  const total = nutritionOf(recipe.ingredients)
  return { recipe, perServing: perServing(total, recipe.servings), total }
}

// the ids turned into recipes with totals. recipes that got deleted are just skipped, same as the backend
export function buildView(ids: PlanIds, recipes: Recipe[], pickedByAi = false): MealPlanView {
  const byId = new Map(recipes.map((recipe) => [recipe.recipeId, recipe]))
  const days = {} as Record<Day, DayPlan>
  for (const day of DAYS) {
    const plan: DayPlan = { meals: {}, calories: 0, protein: 0, carbs: 0, fat: 0 }
    for (const meal of MEAL_TYPES) {
      const recipe = byId.get(ids[day]?.[meal] ?? '')
      if (!recipe) continue
      const view = recipeView(recipe)
      plan.meals[meal] = view
      plan.calories += view.perServing.calories
      plan.protein += view.perServing.protein
      plan.carbs += view.perServing.carbs
      plan.fat += view.perServing.fat
    }
    days[day] = { ...plan, protein: round1(plan.protein), carbs: round1(plan.carbs), fat: round1(plan.fat) }
  }
  return { days, pickedByAi }
}

// back to just ids, for saving a generated plan
export function idsOf(plan: MealPlanView): PlanIds {
  const ids: PlanIds = {}
  for (const day of DAYS) {
    for (const meal of MEAL_TYPES) {
      const recipeId = plan.days[day]?.meals[meal]?.recipe.recipeId
      if (recipeId) ids[day] = { ...ids[day], [meal]: recipeId }
    }
  }
  return ids
}

export const isEmptyPlan = (plan: MealPlanView | null) =>
  !plan || DAYS.every((day) => Object.keys(plan.days[day]?.meals ?? {}).length === 0)

// same as MealPlanService.generate without the llm: the best matches for each meal, rotated over
// the week so the same thing isn't on back to back days (when there's enough to pick from)
export function generateLocal(recipes: Recipe[], prefs: FoodPreferences, req: GenerateRequest): MealPlanView {
  const ids: PlanIds = {}
  const meals = MEAL_TYPES.filter((meal) => meal !== 'snack' || req.includeSnacks)
  for (const meal of meals) {
    const picks = suggestMeals(recipes, prefs, {
      request: req.request,
      mealType: meal,
      count: PICKS_PER_MEAL,
      maxCalories: req.maxCalories,
    }).suggestions.map((suggestion) => suggestion.recipe.recipe.recipeId)
    if (picks.length === 0) continue
    DAYS.forEach((day, i) => {
      ids[day] = { ...ids[day], [meal]: picks[i % picks.length] }
    })
  }
  return buildView(ids, recipes, false)
}

// same checks as MealHandler.generateMealPlan
export function checkGenerate(req: GenerateRequest): string[] {
  const problems: string[] = []
  if (req.request.trim().length > SUGGEST_LIMITS.requestLength) {
    problems.push(`Keep it under ${SUGGEST_LIMITS.requestLength} characters`)
  }
  if (
    req.maxCalories !== null &&
    (!Number.isInteger(req.maxCalories) || req.maxCalories < SUGGEST_LIMITS.minCalories || req.maxCalories > SUGGEST_LIMITS.maxCalories)
  ) {
    problems.push(`Max calories must be ${SUGGEST_LIMITS.minCalories}-${SUGGEST_LIMITS.maxCalories}`)
  }
  return problems
}

// "MONDAY", "breakfast" -> "Monday breakfast"
export const slotLabel = (day: Day, meal: MealType) => `${day[0]}${day.slice(1).toLowerCase()} ${meal}`

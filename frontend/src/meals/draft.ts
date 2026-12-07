import { LIMITS, MEAL_TYPES, RECIPE_TAGS, gramsFor, toFoodItem } from './types'
import type { Food, FoodItem, MealType, Recipe } from './types'

// the recipe builder keeps inputs as strings while editing so a box can be blank,
// they only turn into numbers when it's checked
export type DraftLine = { foodId: string; amount: string; unit: string }

export type RecipeDraft = {
  name: string
  mealType: MealType
  servings: string
  minutes: string
  lines: DraftLine[]
  steps: string[]
  tags: string[]
}

// what gets saved, the hook adds the id, owner and time
export type RecipeFields = Omit<Recipe, 'recipeId' | 'ownerAccountId' | 'updatedAt'>

export function emptyDraft(): RecipeDraft {
  return { name: '', mealType: 'dinner', servings: '1', minutes: '', lines: [], steps: [''], tags: [] }
}

// a recipe back into a draft, for editing or copying one
export function toDraft(recipe: Recipe, name = recipe.name): RecipeDraft {
  return {
    name,
    mealType: recipe.mealType,
    servings: String(recipe.servings),
    minutes: recipe.minutes ? String(recipe.minutes) : '',
    lines: recipe.ingredients.map((item) => ({ foodId: item.foodId ?? '', amount: String(item.amount), unit: item.unit })),
    steps: recipe.steps.length ? [...recipe.steps] : [''],
    tags: [...recipe.tags],
  }
}

// a new line starts at one of the food's portions if it has one ("1 large" egg), otherwise 100 g
export function newLine(food: Food): DraftLine {
  return food.portions.length
    ? { foodId: food.foodId, amount: '1', unit: food.portions[0].label }
    : { foodId: food.foodId, amount: '100', unit: 'g' }
}

// one line's food item, or null if the amount isn't filled in right yet. used for the live totals
export function lineItem(line: DraftLine, findFood: (id: string) => Food | undefined): FoodItem | null {
  const food = findFood(line.foodId)
  const amount = Number(line.amount)
  if (!food || line.amount.trim() === '' || !(amount > 0)) return null
  const grams = gramsFor(food, amount, line.unit)
  if (grams === null || grams > LIMITS.gramsPerIngredient) return null
  return toFoodItem(food, amount, line.unit)
}

// same rules as RecipeService.validate on the backend, every problem at once
export function validateDraft(
  draft: RecipeDraft,
  findFood: (id: string) => Food | undefined,
): { recipe?: RecipeFields; problems: string[] } {
  const problems: string[] = []

  const name = draft.name.trim()
  if (!name) problems.push('Give the recipe a name')
  else if (name.length > LIMITS.nameLength) problems.push(`Name must be at most ${LIMITS.nameLength} characters`)

  if (!MEAL_TYPES.includes(draft.mealType)) problems.push('Pick breakfast, lunch, dinner or snack')

  const servings = Number(draft.servings)
  if (!Number.isInteger(servings) || servings < 1 || servings > LIMITS.servings) {
    problems.push(`Servings must be 1-${LIMITS.servings}`)
  }

  const minutes = draft.minutes.trim() === '' ? 0 : Number(draft.minutes)
  if (!Number.isInteger(minutes) || minutes < 0 || minutes > LIMITS.minutes) {
    problems.push(`Minutes must be 0-${LIMITS.minutes}`)
  }

  if (draft.lines.length === 0) problems.push('Add at least one ingredient')
  if (draft.lines.length > LIMITS.ingredients) problems.push(`A recipe can have at most ${LIMITS.ingredients} ingredients`)

  const ingredients: FoodItem[] = []
  draft.lines.forEach((line, i) => {
    const food = findFood(line.foodId)
    if (!food) {
      problems.push(`Ingredient ${i + 1}: pick a food from the list`)
      return
    }
    const amount = Number(line.amount)
    if (line.amount.trim() === '' || !(amount > 0) || !Number.isFinite(amount)) {
      problems.push(`${food.name}: amount must be more than 0`)
      return
    }
    const grams = gramsFor(food, amount, line.unit)
    if (grams === null) {
      problems.push(`${food.name} can't be measured in '${line.unit}'`)
      return
    }
    if (grams > LIMITS.gramsPerIngredient) {
      problems.push(`${food.name}: that's more than ${LIMITS.gramsPerIngredient} g`)
      return
    }
    ingredients.push(toFoodItem(food, amount, line.unit)!)
  })

  const steps = draft.steps.map((step) => step.trim()).filter(Boolean)
  steps.forEach((step, i) => {
    if (step.length > LIMITS.stepLength) problems.push(`Step ${i + 1} must be at most ${LIMITS.stepLength} characters`)
  })
  if (steps.length > LIMITS.steps) problems.push(`A recipe can have at most ${LIMITS.steps} steps`)

  const tags = [...new Set(draft.tags)].filter((tag) => RECIPE_TAGS.includes(tag))

  if (problems.length) return { problems }
  return { recipe: { name, mealType: draft.mealType, servings, minutes, ingredients, steps, tags }, problems }
}

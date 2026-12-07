// same shapes as the backend's Food, FoodItem, Recipe and Nutrition, so the same json works
// once /api/foods and /api/recipes are hooked up. the math here matches the backend exactly

export type FoodPortion = { label: string; grams: number }

export type Food = {
  foodId: string
  name: string
  category: string
  caloriesPer100g: number
  proteinPer100g: number
  carbsPer100g: number
  fatPer100g: number
  portions: FoodPortion[] // extra units besides g and oz, like "1 large" = 50 g
}

// one ingredient line with its macros already worked out
export type FoodItem = {
  foodId: string | null
  name: string
  amount: number
  unit: string
  calories: number
  protein: number
  carbs: number
  fat: number
}

export type Nutrition = { calories: number; protein: number; carbs: number; fat: number }

export type MealType = 'breakfast' | 'lunch' | 'dinner' | 'snack'

export type Recipe = {
  recipeId: string
  ownerAccountId: string | null // null for built-in recipes
  name: string
  mealType: MealType
  ingredients: FoodItem[]
  steps: string[]
  tags: string[]
  minutes: number
  servings: number
  updatedAt: number
}

// a recipe the way recipes.json has it: ingredients are just foodId + amount + unit
export type RecipeSource = Omit<Recipe, 'ingredients' | 'ownerAccountId' | 'updatedAt'> & {
  ingredients: { foodId: string; amount: number; unit: string }[]
}

export const MEAL_TYPES: MealType[] = ['breakfast', 'lunch', 'dinner', 'snack']
export const RECIPE_TAGS = ['vegetarian', 'vegan', 'gluten-free', 'dairy-free', 'keto', 'high-protein', 'quick']
export const GRAMS_PER_OZ = 28.3495

// same limits as RecipeService
export const LIMITS = {
  nameLength: 60,
  servings: 20,
  minutes: 1440,
  ingredients: 30,
  steps: 30,
  stepLength: 300,
  gramsPerIngredient: 5000,
} as const

// 33.75 -> 33.8
export const round1 = (value: number) => Math.round(value * 10) / 10

// every unit a food can be measured in
export function unitNames(food: Food): string[] {
  return ['g', 'oz', ...food.portions.map((portion) => portion.label)]
}

// grams for an amount, or null if the food can't be measured in that unit
export function gramsFor(food: Food, amount: number, unit: string): number | null {
  const wanted = unit.trim().toLowerCase()
  if (wanted === 'g') return amount
  if (wanted === 'oz') return amount * GRAMS_PER_OZ
  const portion = food.portions.find((p) => p.label.toLowerCase() === wanted)
  return portion ? amount * portion.grams : null
}

// works out one ingredient line's macros from the food's per 100 g numbers
export function toFoodItem(food: Food, amount: number, unit: string): FoodItem | null {
  const grams = gramsFor(food, amount, unit)
  if (grams === null) return null
  const scale = grams / 100
  return {
    foodId: food.foodId,
    name: food.name,
    amount,
    unit: unitNames(food).find((name) => name.toLowerCase() === unit.trim().toLowerCase()) ?? unit,
    calories: Math.round(food.caloriesPer100g * scale),
    protein: round1(food.proteinPer100g * scale),
    carbs: round1(food.carbsPer100g * scale),
    fat: round1(food.fatPer100g * scale),
  }
}

export function nutritionOf(items: FoodItem[]): Nutrition {
  const total = items.reduce(
    (sum, item) => ({
      calories: sum.calories + item.calories,
      protein: sum.protein + item.protein,
      carbs: sum.carbs + item.carbs,
      fat: sum.fat + item.fat,
    }),
    { calories: 0, protein: 0, carbs: 0, fat: 0 },
  )
  return { calories: total.calories, protein: round1(total.protein), carbs: round1(total.carbs), fat: round1(total.fat) }
}

export function perServing(total: Nutrition, servings: number): Nutrition {
  const by = Math.max(1, servings)
  return {
    calories: Math.round(total.calories / by),
    protein: round1(total.protein / by),
    carbs: round1(total.carbs / by),
    fat: round1(total.fat / by),
  }
}

// "Gluten Free" -> "gluten-free"
export const asTag = (text: string) => text.trim().toLowerCase().replace(/[\s_]+/g, '-')

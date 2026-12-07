// copies the backend's foods.json and recipes.json into src/meals/data.ts so the meals tab
// can use them before the backend runs. run it with: npm run copy-meal-data
import { readFileSync, writeFileSync } from 'node:fs'
import { dirname, join } from 'node:path'
import { fileURLToPath } from 'node:url'

const here = dirname(fileURLToPath(import.meta.url))
const resources = join(here, '..', '..', 'backend', 'src', 'main', 'resources')
const out = join(here, '..', 'src', 'meals', 'data.ts')

const foods = JSON.parse(readFileSync(join(resources, 'foods.json'), 'utf8'))
const recipes = JSON.parse(readFileSync(join(resources, 'recipes.json'), 'utf8'))

const lines = [
  "// copy of backend/src/main/resources/foods.json and recipes.json for food search and the",
  "// built-in recipes. don't edit by hand, change the json files and run: npm run copy-meal-data",
  "// food search uses this even with a backend, the built-in recipes here show until the backend's copy loads",
  '',
  "import type { Food, RecipeSource } from './types'",
  '',
  'export const FOODS: Food[] = [',
  ...foods.map((food) => `  ${JSON.stringify(food)},`),
  ']',
  '',
  '// ingredients only have foodId, amount and unit, the macros get filled in from FOODS',
  'export const BUILT_IN_RECIPES: RecipeSource[] = [',
  ...recipes.map((recipe) => `  ${JSON.stringify(recipe)},`),
  ']',
  '',
]

writeFileSync(out, lines.join('\n'))
console.log(`copied ${foods.length} foods and ${recipes.length} recipes to src/meals/data.ts`)

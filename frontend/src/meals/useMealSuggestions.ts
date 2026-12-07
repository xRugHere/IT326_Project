import { api, hasBackend } from '../api'
import { useProfile } from '../profile/useProfile'
import { suggestMeals } from './suggest'
import type { FoodPreferences, MealSuggestions, SuggestMealsRequest } from './suggest'
import type { Recipe } from './types'

// with a backend: POST /api/meals/suggestions, which reads the food preferences off the account
// itself and can use the llm. without one (no VITE_API_URL): the local copy in suggest.ts, no llm.
// either way the screen gets a MealSuggestions back

export function useMealSuggestions(recipes: Recipe[]) {
  const { profile } = useProfile()

  // shown on the screen so it's clear why some recipes never come up
  const preferences: FoodPreferences = {
    allergies: profile.allergies,
    dislikedFoods: profile.dislikedFoods,
    favoriteFoods: profile.favoriteFoods,
    dietaryRestrictions: profile.dietaryRestrictions,
  }

  // throws an ApiError if the backend says no, the screen shows its message
  async function suggest(request: SuggestMealsRequest): Promise<MealSuggestions> {
    if (hasBackend) return api<MealSuggestions>('/api/meals/suggestions', { method: 'POST', body: request })
    return suggestMeals(recipes, preferences, request)
  }

  return { preferences, suggest }
}

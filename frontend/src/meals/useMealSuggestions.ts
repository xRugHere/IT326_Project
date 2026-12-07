import { useProfile } from '../profile/useProfile'
import { suggestMeals } from './suggest'
import type { FoodPreferences, MealSuggestions, SuggestMealsRequest } from './suggest'
import type { Recipe } from './types'

// TODO: swap the local suggestMeals for the backend once it runs:
//   POST /api/meals/suggestions with the request as the body (and the login token).
//   the backend reads the food preferences off the account itself, and the response is already
//   a MealSuggestions, so only the inside of suggest() changes. it's async now so the screen
//   already handles waiting on the llm

export function useMealSuggestions(recipes: Recipe[]) {
  const { profile } = useProfile()

  const preferences: FoodPreferences = {
    allergies: profile.allergies,
    dislikedFoods: profile.dislikedFoods,
    favoriteFoods: profile.favoriteFoods,
    dietaryRestrictions: profile.dietaryRestrictions,
  }

  async function suggest(request: SuggestMealsRequest): Promise<MealSuggestions> {
    return suggestMeals(recipes, preferences, request)
  }

  return { preferences, suggest }
}

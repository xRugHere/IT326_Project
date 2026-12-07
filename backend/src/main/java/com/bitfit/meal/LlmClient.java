package com.bitfit.meal;

import java.util.List;

import com.bitfit.model.Recipe;

/**
 * anything that can pick recipes for a user. MealService only knows about this interface, so
 * the app uses {@link ChatLlmClient} and tests can pass in a one line stand in instead
 */
public interface LlmClient {

    /** one recipe the llm picked, plus a short reason we can show the user (can be null) */
    record RecipePick(String recipeId, String reason) {
    }

    /**
     * picks up to {@code count} recipes from the shortlist that best fit what the user asked for.
     * can throw if something goes wrong, MealService falls back to its own order when it does
     */
    List<RecipePick> pickRecipes(String userRequest, List<Recipe> shortlist, int count);
}

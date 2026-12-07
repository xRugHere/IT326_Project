package com.bitfit.meal;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.bitfit.model.Recipe;

/**
 * REPOSITORY layer: the only place that reads or writes recipes.
 * built-in recipes always come from {@link FoodCatalog}, users' own recipes are stored in
 * {@link FirestoreRecipeRepository} in production and {@link InMemoryRecipeRepository} for local runs and tests
 */
public interface RecipeRepository {

    /** a built-in recipe or anyone's own recipe, the service checks who's allowed to see it */
    Optional<Recipe> findById(String recipeId);

    List<Recipe> findBuiltIn();

    List<Recipe> findByOwner(String accountId);

    /** inserts or replaces one of a user's recipes and returns it */
    Recipe save(Recipe recipe);

    void delete(String recipeId);

    /** everything this account can see: the built-ins, then their own */
    default List<Recipe> findVisibleTo(String accountId) {
        List<Recipe> visible = new ArrayList<>(findBuiltIn());
        if (accountId != null) {
            visible.addAll(findByOwner(accountId));
        }
        return visible;
    }
}

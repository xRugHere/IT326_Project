package com.bitfit.meal;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ExecutionException;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

import com.bitfit.model.Recipe;
import com.google.api.core.ApiFuture;
import com.google.cloud.firestore.DocumentSnapshot;
import com.google.cloud.firestore.Firestore;

/**
 * stores users' own recipes in the firestore collection "recipes" (document id = recipe id).
 * built-ins still come from the file. active with the "firebase" profile
 */
@Repository
@Profile("firebase")
public class FirestoreRecipeRepository implements RecipeRepository {

    private static final String RECIPES = "recipes";

    private final Firestore firestore;
    private final List<Recipe> builtIn;

    public FirestoreRecipeRepository(Firestore firestore, FoodCatalog catalog) {
        this.firestore = firestore;
        this.builtIn = catalog.builtInRecipes();
    }

    @Override
    public Optional<Recipe> findById(String recipeId) {
        if (recipeId == null) {
            return Optional.empty();
        }
        Optional<Recipe> fromFile = builtIn.stream().filter(recipe -> recipeId.equals(recipe.getRecipeId())).findFirst();
        if (fromFile.isPresent()) {
            return fromFile;
        }
        DocumentSnapshot snapshot = await(firestore.collection(RECIPES).document(recipeId).get());
        return Optional.ofNullable(snapshot.exists() ? snapshot.toObject(Recipe.class) : null);
    }

    @Override
    public List<Recipe> findBuiltIn() {
        return builtIn;
    }

    @Override
    public List<Recipe> findByOwner(String accountId) {
        // sort here instead of in the query so firestore doesn't need a composite index
        return await(firestore.collection(RECIPES).whereEqualTo("ownerAccountId", accountId).get())
                .toObjects(Recipe.class).stream()
                .sorted(Comparator.comparing(Recipe::getName, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    @Override
    public Recipe save(Recipe recipe) {
        await(firestore.collection(RECIPES).document(recipe.getRecipeId()).set(recipe));
        return recipe;
    }

    @Override
    public void delete(String recipeId) {
        await(firestore.collection(RECIPES).document(recipeId).delete());
    }

    private static <T> T await(ApiFuture<T> future) {
        try {
            return future.get();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while talking to Firestore", e);
        } catch (ExecutionException e) {
            throw new IllegalStateException("Firestore request failed", e.getCause());
        }
    }
}

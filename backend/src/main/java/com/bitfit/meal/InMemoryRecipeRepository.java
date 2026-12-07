package com.bitfit.meal;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

import com.bitfit.model.Recipe;

/** keeps users' own recipes in memory for local runs and tests (when the "firebase" profile is off) */
@Repository
@Profile("!firebase")
public class InMemoryRecipeRepository implements RecipeRepository {

    private final List<Recipe> builtIn;
    private final Map<String, Recipe> userRecipes = new ConcurrentHashMap<>();

    @Autowired
    public InMemoryRecipeRepository(FoodCatalog catalog) {
        this(catalog.builtInRecipes());
    }

    // tests use this one so they can pass in their own built-ins
    InMemoryRecipeRepository(List<Recipe> builtIn) {
        this.builtIn = List.copyOf(builtIn);
    }

    @Override
    public Optional<Recipe> findById(String recipeId) {
        if (recipeId == null) {
            return Optional.empty();
        }
        return builtIn.stream().filter(recipe -> recipeId.equals(recipe.getRecipeId())).findFirst()
                .or(() -> Optional.ofNullable(userRecipes.get(recipeId)));
    }

    @Override
    public List<Recipe> findBuiltIn() {
        return builtIn;
    }

    @Override
    public List<Recipe> findByOwner(String accountId) {
        return userRecipes.values().stream()
                .filter(recipe -> accountId.equals(recipe.getOwnerAccountId()))
                .sorted(Comparator.comparing(Recipe::getName, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    @Override
    public Recipe save(Recipe recipe) {
        userRecipes.put(recipe.getRecipeId(), recipe);
        return recipe;
    }

    @Override
    public void delete(String recipeId) {
        userRecipes.remove(recipeId);
    }
}

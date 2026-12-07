package com.bitfit.meal;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.bitfit.meal.MealService.MealSuggestions;
import com.bitfit.meal.MealService.SuggestMealsRequest;
import com.bitfit.meal.RecipeService.RecipeRequest;
import com.bitfit.meal.RecipeService.RecipeView;
import com.bitfit.model.Food;

/**
 * CONTROLLER layer: maps http requests to the handler, no logic in here.
 * every request needs "Authorization: Bearer <Firebase ID token>".
 * every recipe comes back as { recipe, perServing, total } with the macros added up
 *
 *   GET    /api/foods?q=chick&limit=20     foods matching the search (macros per 100 g + portions)   200 / 400
 *   GET    /api/foods/{id}                 one food                                                 200 / 404
 *
 *   GET    /api/recipes                    built-ins + mine (?mine=true for only mine)              200
 *   GET    /api/recipes/{id}               one recipe (built-in or mine)                            200 / 404
 *   POST   /api/recipes/preview            check a recipe and add up its macros, not saved          200 / 400
 *   POST   /api/recipes                    save a new recipe of mine                                201 / 400
 *   PUT    /api/recipes/{id}               replace one of my recipes                                200 / 400 / 403 / 404
 *   DELETE /api/recipes/{id}               delete one of my recipes                                 204 / 403 / 404
 *
 *   POST   /api/meals/suggestions          recipes picked for me, from built-ins and my own         200 / 400
 *                                          (body: SuggestMealsRequest)
 *
 * TODO: POST /api/meals/plan to add a picked recipe to my weekly meal plan (see MealService)
 */
@RestController
@RequestMapping("/api")
public class MealController {

    private static final String AUTH = "Authorization";

    private final MealHandler handler;

    public MealController(MealHandler handler) {
        this.handler = handler;
    }

    @GetMapping("/foods")
    public ResponseEntity<List<Food>> searchFoods(@RequestHeader(name = AUTH, required = false) String auth,
                                                  @RequestParam(name = "q", required = false) String query,
                                                  @RequestParam(name = "limit", required = false) Integer limit) {
        return ResponseEntity.ok(handler.searchFoods(auth, query, limit));
    }

    @GetMapping("/foods/{id}")
    public ResponseEntity<Food> getFood(@RequestHeader(name = AUTH, required = false) String auth,
                                        @PathVariable("id") String foodId) {
        return ResponseEntity.ok(handler.getFood(auth, foodId));
    }

    @GetMapping("/recipes")
    public ResponseEntity<List<RecipeView>> getRecipes(@RequestHeader(name = AUTH, required = false) String auth,
                                                       @RequestParam(name = "mine", required = false, defaultValue = "false") boolean mine) {
        return ResponseEntity.ok(handler.getRecipes(auth, mine));
    }

    @GetMapping("/recipes/{id}")
    public ResponseEntity<RecipeView> getRecipe(@RequestHeader(name = AUTH, required = false) String auth,
                                                @PathVariable("id") String recipeId) {
        return ResponseEntity.ok(handler.getRecipe(auth, recipeId));
    }

    @PostMapping("/recipes/preview")
    public ResponseEntity<RecipeView> preview(@RequestHeader(name = AUTH, required = false) String auth,
                                              @RequestBody(required = false) RecipeRequest request) {
        return ResponseEntity.ok(handler.preview(auth, request));
    }

    @PostMapping("/recipes")
    public ResponseEntity<RecipeView> createRecipe(@RequestHeader(name = AUTH, required = false) String auth,
                                                   @RequestBody(required = false) RecipeRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(handler.createRecipe(auth, request));
    }

    @PutMapping("/recipes/{id}")
    public ResponseEntity<RecipeView> updateRecipe(@RequestHeader(name = AUTH, required = false) String auth,
                                                   @PathVariable("id") String recipeId,
                                                   @RequestBody(required = false) RecipeRequest request) {
        return ResponseEntity.ok(handler.updateRecipe(auth, recipeId, request));
    }

    @DeleteMapping("/recipes/{id}")
    public ResponseEntity<Void> deleteRecipe(@RequestHeader(name = AUTH, required = false) String auth,
                                             @PathVariable("id") String recipeId) {
        handler.deleteRecipe(auth, recipeId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/meals/suggestions")
    public ResponseEntity<MealSuggestions> suggestMeals(@RequestHeader(name = AUTH, required = false) String auth,
                                                        @RequestBody(required = false) SuggestMealsRequest request) {
        return ResponseEntity.ok(handler.suggestMeals(auth, request));
    }
}

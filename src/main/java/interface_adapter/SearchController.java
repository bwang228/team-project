package interface_adapter;

import entity.Recipe;
import usecase.search.SearchInputBoundary;

import java.util.List;

public final class SearchController {
    private final SearchInputBoundary input;

    public SearchController(SearchInputBoundary input) {
        this.input = input;
    }

    public List<Recipe> search(List<String> pantry) {
        return input.searchByIngredients(pantry);
    }

    public Recipe details(String recipeId) {
        return input.getRecipe(recipeId);
    }

    public List<String> missingIngredients(Recipe recipe, List<String> pantry) {
        return input.missingIngredients(recipe, pantry);
    }
}

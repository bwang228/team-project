package usecase.search;

import entity.Recipe;
import usecase.RecipeCatalog;
import java.util.List;

/** UC1 implementation slot. */
public final class SearchInteractor implements SearchInputBoundary {
    private final RecipeCatalog recipes;
    public SearchInteractor(RecipeCatalog recipes) { this.recipes = recipes; }
    @Override public List<Recipe> searchByIngredients(List<String> pantryIngredients) {
        throw new UnsupportedOperationException("UC1 search implementation pending");
    }
    @Override public Recipe getRecipe(String recipeId) {
        throw new UnsupportedOperationException("UC1 recipe details implementation pending");
    }
    @Override public List<String> missingIngredients(Recipe recipe, List<String> pantryIngredients) {
        throw new UnsupportedOperationException("UC1 missing ingredients implementation pending");
    }
}

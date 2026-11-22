package usecase.filter;

import entity.Recipe;
import usecase.RecipeCatalog;
import usecase.RecipeQuery;
import java.util.List;

/** UC2 implementation slot. */
public final class FilterInteractor implements FilterInputBoundary {
    private final RecipeCatalog recipes;
    public FilterInteractor(RecipeCatalog recipes) { this.recipes = recipes; }
    @Override public List<Recipe> filter(RecipeQuery query) {
        throw new UnsupportedOperationException("UC2 filtering implementation pending");
    }
}

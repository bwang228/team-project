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
        if (query == null) {
            throw new IllegalArgumentException("Filter query must not be null.");
        }

        Double maxCalories = query.getMaxCaloriesPerServing();
        if (maxCalories != null && (!Double.isFinite(maxCalories) || maxCalories < 0)) {
            throw new IllegalArgumentException("Maximum calories must be a finite non-negative number.");
        }

        Double minProtein = query.getMinProteinGramsPerServing();
        if (minProtein != null && (!Double.isFinite(minProtein) || minProtein < 0)) {
            throw new IllegalArgumentException("Minimum protein must be a finite non-negative number.");
        }

        // The shared gateway handles API requests and maps the response to Recipe objects.
        // Empty results and API exceptions are passed on without being changed.
        return recipes.searchFiltered(query);
    }
}

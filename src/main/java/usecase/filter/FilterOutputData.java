package usecase.filter;

import java.util.List;

/** Immutable successful UC2 search output.
 * An empty recipe list means the search succeeded with no matches, not an API failure.
 */
public final class FilterOutputData {
    private final List<FilterRecipeData> recipes;
    private final List<String> pantryIngredients;

    public FilterOutputData(List<FilterRecipeData> recipes) {
        this(recipes, List.of());
    }

    public FilterOutputData(List<FilterRecipeData> recipes, List<String> pantryIngredients) {
        this.recipes = List.copyOf(recipes);
        this.pantryIngredients = List.copyOf(pantryIngredients);
    }

    /** Normalized pantry snapshot actually sent to the gateway; empty in independent mode. */
    public List<String> getPantryIngredients() { return pantryIngredients; }

    public List<FilterRecipeData> getRecipes() {
        return recipes;
    }
}

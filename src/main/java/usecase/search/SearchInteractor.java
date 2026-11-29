package usecase.search;

import entity.Recipe;
import usecase.RecipeCatalog;

import java.util.ArrayList;
import java.util.List;

/** UC1 implementation slot. */
public final class SearchInteractor implements SearchInputBoundary {
    private final RecipeCatalog recipes;
    public SearchInteractor(RecipeCatalog recipes) { this.recipes = recipes; }

    @Override public List<Recipe> searchByIngredients(List<String> ingredients) {
        List<String> availableIngredients = new ArrayList<>();

        // Clean the input
        for (String ingredient : ingredients) {
            String name = ingredient.trim().toLowerCase();

            if (!name.isEmpty() && !availableIngredients.contains(name)) {
                availableIngredients.add(name);
            }
        }

        if (availableIngredients.isEmpty()) {
            throw new IllegalArgumentException("Enter at least one ingredient.");
        }

        // Search for recipes
        List<Recipe> results = new ArrayList<>(
                recipes.searchByIngredients(availableIngredients));

        // Sort by number of missing ingredients
        for (int i = 0; i < results.size(); i++) {
            for (int j = i + 1; j < results.size(); j++) {
                Recipe a = results.get(i);
                Recipe b = results.get(j);

                if (missingIngredients(a, availableIngredients).size() >
                        missingIngredients(b, availableIngredients).size()) {
                    results.set(i, b);
                    results.set(j, a);
                }
            }
        }
        return results;
    }

    @Override public Recipe getRecipe(String id) {
        throw new UnsupportedOperationException("UC1 recipe details implementation pending");
    }
    @Override public List<String> missingIngredients(Recipe recipe, List<String> pantryIngredients) {
        throw new UnsupportedOperationException("UC1 missing ingredients implementation pending");
    }
}

package usecase.search;

import entity.Ingredient;
import entity.Recipe;
import usecase.RecipeCatalog;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Searches recipes and ranks them by the number of ingredients missing from the pantry. */
public final class SearchInteractor implements SearchInputBoundary {
    private final RecipeCatalog recipes;

    public SearchInteractor(RecipeCatalog recipes) {
        this.recipes = recipes;
    }

    @Override
    public List<Recipe> searchByIngredients(List<String> ingredients) {
        Set<String> availableIngredients = normalizePantry(ingredients);
        if (availableIngredients.isEmpty()) {
            throw new IllegalArgumentException("Enter at least one ingredient.");
        }

        List<Recipe> rankedRecipes = new ArrayList<>();
        List<Integer> missingCounts = new ArrayList<>();
        for (Recipe recipe : recipes.searchByIngredients(new ArrayList<>(availableIngredients))) {
            int missingCount = findMissingIngredients(recipe, availableIngredients).size();

            // Insert after recipes with the same count to keep their catalog order.
            int index = missingCounts.size();
            while (index > 0 && missingCount < missingCounts.get(index - 1)) {
                index--;
            }
            rankedRecipes.add(index, recipe);
            missingCounts.add(index, missingCount);
        }
        return rankedRecipes;
    }

    @Override
    public Recipe getRecipe(String recipeId) {
        Recipe recipe = recipes.findById(recipeId).orElse(null);
        if (recipe == null) {
            throw new IllegalArgumentException("Recipe not found.");
        }
        return recipe;
    }

    @Override
    public List<String> missingIngredients(Recipe recipe, List<String> pantryIngredients) {
        return findMissingIngredients(recipe, normalizePantry(pantryIngredients));
    }

    private static List<String> findMissingIngredients(Recipe recipe, Set<String> pantry) {
        List<String> missing = new ArrayList<>();
        Set<String> missingNames = new LinkedHashSet<>();
        for (Ingredient ingredient : recipe.getIngredients()) {
            String displayName = ingredient.getName().trim();
            String name = displayName.toLowerCase(Locale.ROOT);
            if (!name.isEmpty() && !pantry.contains(name) && missingNames.add(name)) {
                missing.add(displayName);
            }
        }
        return missing;
    }

    private static Set<String> normalizePantry(List<String> ingredients) {
        Set<String> names = new LinkedHashSet<>();
        if (ingredients != null) {
            for (String ingredient : ingredients) {
                if (ingredient != null) {
                    String name = ingredient.trim().toLowerCase(Locale.ROOT);
                    if (!name.isEmpty()) {
                        names.add(name);
                    }
                }
            }
        }
        return names;
    }
}

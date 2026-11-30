package usecase.filter;

import entity.NutritionInfo;
import entity.Ingredient;
import entity.Recipe;
import usecase.RecipeCatalog;
import usecase.RecipeDataAccessException;
import usecase.RecipeQuery;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

/** UC2 search with optional required ingredients copied from the Search form. */
public final class FilterInteractor implements FilterInputBoundary {
    private static final Set<String> SUPPORTED_TAGS = Set.of(
        "vegetarian", "vegan", "gluten free", "dairy free", "nut free", "high protein");
    private final RecipeCatalog recipes;
    private final FilterOutputBoundary presenter;

    public FilterInteractor(RecipeCatalog recipes, FilterOutputBoundary presenter) {
        this.recipes = Objects.requireNonNull(recipes, "recipes");
        this.presenter = Objects.requireNonNull(presenter, "presenter");
    }

    @Override
    public void filter(FilterInputData inputData) {
        final FilterOutputData output;
        try {
            RecipeQuery query = validatedQuery(inputData);
            List<FilterRecipeData> summaries = new ArrayList<>();
            for (Recipe recipe : recipes.searchFiltered(query)) {
                NutritionInfo nutrition = recipe.getNutrition();
                summaries.add(new FilterRecipeData(recipe.getId(), recipe.getTitle(), recipe.getDietaryTags(),
                    nutrition == null ? null : nutrition.getCalories(),
                    nutrition == null ? null : nutrition.getProteinGrams(),
                    nutrition == null ? null : nutrition.getCarbsGrams(),
                    nutrition == null ? null : nutrition.getFatGrams(),
                    inputData.isUsingPantryIngredients() ? missingIngredients(recipe, query.getIngredients()) : null));
            }
            output = new FilterOutputData(summaries, query.getIngredients());
        } catch (IllegalArgumentException | RecipeDataAccessException exception) {
            presenter.prepareFailView(exception.getMessage());
            return;
        }
        presenter.prepareSuccessView(output);
    }

    private RecipeQuery validatedQuery(FilterInputData inputData) {
        if (inputData == null) throw new IllegalArgumentException("Filter input must not be null.");
        Double maxCalories = inputData.getMaxCaloriesPerServing();
        Double minProtein = inputData.getMinProteinGramsPerServing();
        validateNumber(maxCalories, "Maximum calories");
        validateNumber(minProtein, "Minimum protein");

        Set<String> tags = new LinkedHashSet<>();
        for (String tag : inputData.getDietaryTags()) {
            String normalized = tag.trim().toLowerCase(Locale.ROOT).replace('-', ' ');
            if (normalized.equals("any diet")) continue;
            if (!SUPPORTED_TAGS.contains(normalized)) {
                throw new IllegalArgumentException("Unsupported dietary option: " + tag);
            }
            tags.add(normalized);
        }
        if (tags.isEmpty() && maxCalories == null && minProtein == null) {
            throw new IllegalArgumentException("Choose at least one dietary restriction or nutritional limit.");
        }
        // High protein is a nutritional preset; combined conditions use the stricter minimum.
        if (tags.contains("high protein")) minProtein = minProtein == null ? 25.0 : Math.max(25.0, minProtein);
        Set<String> pantry = new LinkedHashSet<>();
        if (inputData.isUsingPantryIngredients()) {
            for (String ingredient : inputData.getPantryIngredients()) {
                String name = ingredient.trim().toLowerCase(Locale.ROOT);
                if (!name.isEmpty()) pantry.add(name);
            }
            if (pantry.isEmpty()) {
                throw new IllegalArgumentException("Enter ingredients in Search before enabling Use ingredients from Search.");
            }
        }
        return new RecipeQuery(new ArrayList<>(pantry), tags, maxCalories, minProtein);
    }

    // Same name-based comparison as UC1: ignore case/whitespace and duplicate ingredient names.
    private List<String> missingIngredients(Recipe recipe, List<String> pantryIngredients) {
        Set<String> pantry = new LinkedHashSet<>(pantryIngredients);
        Set<String> seen = new LinkedHashSet<>();
        List<String> missing = new ArrayList<>();
        for (Ingredient ingredient : recipe.getIngredients()) {
            String displayName = ingredient.getName().trim();
            String name = displayName.toLowerCase(Locale.ROOT);
            if (!name.isEmpty() && !pantry.contains(name) && seen.add(name)) missing.add(displayName);
        }
        return missing;
    }

    private void validateNumber(Double value, String name) {
        if (value != null && (!Double.isFinite(value) || value < 0)) {
            throw new IllegalArgumentException(name + " must be a finite non-negative number.");
        }
    }
}

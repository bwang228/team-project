package usecase.filter;

import java.util.Objects;
import java.util.Set;
import java.util.List;

/** Immutable data for one UC2 search result, independent of API and UI classes.
 * Nutrition values are per serving: calories in kcal and macronutrients in grams.
 * A null nutrition value means unknown, not zero.
 */
public final class FilterRecipeData {
    private final List<String> missingIngredients;
    private final String recipeId;
    private final String title;
    private final Set<String> dietaryTags;
    private final Double caloriesPerServing;
    private final Double proteinGramsPerServing;
    private final Double carbsGramsPerServing;
    private final Double fatGramsPerServing;

    public FilterRecipeData(String recipeId, String title, Set<String> dietaryTags,
                            Double caloriesPerServing, Double proteinGramsPerServing,
                            Double carbsGramsPerServing, Double fatGramsPerServing) {
        this(recipeId, title, dietaryTags, caloriesPerServing, proteinGramsPerServing,
            carbsGramsPerServing, fatGramsPerServing, null);
    }

    public FilterRecipeData(String recipeId, String title, Set<String> dietaryTags,
                            Double caloriesPerServing, Double proteinGramsPerServing,
                            Double carbsGramsPerServing, Double fatGramsPerServing,
                            List<String> missingIngredients) {
        this.missingIngredients = missingIngredients == null ? null : List.copyOf(missingIngredients);
        this.recipeId = Objects.requireNonNull(recipeId, "recipeId");
        this.title = Objects.requireNonNull(title, "title");
        this.dietaryTags = Set.copyOf(dietaryTags);
        this.caloriesPerServing = caloriesPerServing;
        this.proteinGramsPerServing = proteinGramsPerServing;
        this.carbsGramsPerServing = carbsGramsPerServing;
        this.fatGramsPerServing = fatGramsPerServing;
    }

    /** Null means no pantry comparison; an empty list means no missing ingredients. */
    public List<String> getMissingIngredients() { return missingIngredients; }

    public String getRecipeId() {
        return recipeId;
    }

    public String getTitle() {
        return title;
    }

    public Set<String> getDietaryTags() {
        return dietaryTags;
    }

    public Double getCaloriesPerServing() {
        return caloriesPerServing;
    }

    public Double getProteinGramsPerServing() {
        return proteinGramsPerServing;
    }

    public Double getCarbsGramsPerServing() {
        return carbsGramsPerServing;
    }

    public Double getFatGramsPerServing() {
        return fatGramsPerServing;
    }
}

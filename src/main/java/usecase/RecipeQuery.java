package usecase;

import java.util.List;
import java.util.Set;

/** Shared search input; a provider adapter translates these fields to API parameters. */
public final class RecipeQuery {
    private final List<String> ingredients;
    private final Set<String> dietaryTags;
    private final Double maxCaloriesPerServing;
    private final Double minProteinGramsPerServing;

    public RecipeQuery(List<String> ingredients, Set<String> dietaryTags,
                       Double maxCaloriesPerServing, Double minProteinGramsPerServing) {
        this.ingredients = List.copyOf(ingredients);
        this.dietaryTags = Set.copyOf(dietaryTags);
        this.maxCaloriesPerServing = maxCaloriesPerServing;
        this.minProteinGramsPerServing = minProteinGramsPerServing;
    }

    public List<String> getIngredients() { return ingredients; }
    public Set<String> getDietaryTags() { return dietaryTags; }
    public Double getMaxCaloriesPerServing() { return maxCaloriesPerServing; }
    public Double getMinProteinGramsPerServing() { return minProteinGramsPerServing; }
}

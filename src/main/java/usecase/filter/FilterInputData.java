package usecase.filter;

import java.util.Set;
import java.util.List;

/** Immutable UC2 input with an optional snapshot of Search pantry ingredients.
 * An empty dietary tag set means no dietary restriction; null numeric bounds mean no limit.
 * Business validation belongs in FilterInteractor.
 */
public final class FilterInputData {
    private final boolean usePantryIngredients;
    private final List<String> pantryIngredients;
    private final Set<String> dietaryTags;
    private final Double maxCaloriesPerServing;
    private final Double minProteinGramsPerServing;

    public FilterInputData(Set<String> dietaryTags, Double maxCaloriesPerServing,
                           Double minProteinGramsPerServing) {
        this(dietaryTags, maxCaloriesPerServing, minProteinGramsPerServing, false, List.of());
    }

    public FilterInputData(Set<String> dietaryTags, Double maxCaloriesPerServing,
                           Double minProteinGramsPerServing, boolean usePantryIngredients,
                           List<String> pantryIngredients) {
        this.usePantryIngredients = usePantryIngredients;
        this.pantryIngredients = List.copyOf(pantryIngredients);
        this.dietaryTags = Set.copyOf(dietaryTags);
        this.maxCaloriesPerServing = maxCaloriesPerServing;
        this.minProteinGramsPerServing = minProteinGramsPerServing;
    }

    public boolean isUsingPantryIngredients() { return usePantryIngredients; }

    public List<String> getPantryIngredients() { return pantryIngredients; }

    public Set<String> getDietaryTags() {
        return dietaryTags;
    }

    public Double getMaxCaloriesPerServing() {
        return maxCaloriesPerServing;
    }

    public Double getMinProteinGramsPerServing() {
        return minProteinGramsPerServing;
    }
}

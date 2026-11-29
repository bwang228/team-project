package usecase.filter;

import java.util.Set;

/** Immutable UC2 input, independent of UC1's ingredient search.
 * An empty dietary tag set means no dietary restriction; null numeric bounds mean no limit.
 * Business validation belongs in FilterInteractor.
 */
public final class FilterInputData {
    private final Set<String> dietaryTags;
    private final Double maxCaloriesPerServing;
    private final Double minProteinGramsPerServing;

    public FilterInputData(Set<String> dietaryTags, Double maxCaloriesPerServing,
                           Double minProteinGramsPerServing) {
        this.dietaryTags = Set.copyOf(dietaryTags);
        this.maxCaloriesPerServing = maxCaloriesPerServing;
        this.minProteinGramsPerServing = minProteinGramsPerServing;
    }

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

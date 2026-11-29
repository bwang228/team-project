package interface_adapter;

import usecase.filter.FilterInputBoundary;
import usecase.filter.FilterInputData;
import usecase.filter.FilterOutputBoundary;

import java.util.Objects;
import java.util.Set;
import java.util.List;

/** Converts form text into UC2 input; business validation stays in the interactor. */
public final class FilterController {
    private final FilterInputBoundary input;
    private final FilterOutputBoundary presenter;

    public FilterController(FilterInputBoundary input, FilterOutputBoundary presenter) {
        this.input = Objects.requireNonNull(input, "input");
        this.presenter = Objects.requireNonNull(presenter, "presenter");
    }

    public void filter(FilterInputData inputData) {
        input.filter(inputData);
    }

    public void filter(Set<String> dietaryTags, String maxCaloriesText, String minProteinText) {
        filter(dietaryTags, maxCaloriesText, minProteinText, false, List.of());
    }

    public void filter(Set<String> dietaryTags, String maxCaloriesText, String minProteinText,
                       boolean usePantryIngredients, List<String> pantryIngredients) {
        final FilterInputData data;
        try {
            data = new FilterInputData(dietaryTags,
                parseOptionalNumber(maxCaloriesText, "Maximum calories"),
                parseOptionalNumber(minProteinText, "Minimum protein"), usePantryIngredients, pantryIngredients);
        } catch (IllegalArgumentException exception) {
            presenter.prepareFailView(exception.getMessage());
            return;
        }
        input.filter(data);
    }

    private Double parseOptionalNumber(String text, String label) {
        if (text == null || text.trim().isEmpty()) return null;
        try {
            return Double.valueOf(text.trim());
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException(label + " must be a number (use a decimal point if needed).");
        }
    }
}

package interface_adapter;

import usecase.filter.FilterOutputBoundary;
import usecase.filter.FilterOutputData;
import usecase.filter.FilterRecipeData;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.stream.Collectors;

/** Formats UC2 output without importing Swing or the shared Recipe entity. */
public final class FilterPresenter implements FilterOutputBoundary {
    private final FilterViewModel viewModel;

    public FilterPresenter(FilterViewModel viewModel) {
        this.viewModel = Objects.requireNonNull(viewModel, "viewModel");
    }

    @Override
    public void prepareSuccessView(FilterOutputData outputData) {
        List<FilterViewModel.Row> rows = new ArrayList<>();
        for (FilterRecipeData recipe : outputData.getRecipes()) {
            String diets = recipe.getDietaryTags().stream().sorted(String.CASE_INSENSITIVE_ORDER)
                .collect(Collectors.joining(", "));
            rows.add(new FilterViewModel.Row(recipe.getRecipeId(), recipe.getTitle(),
                diets.isEmpty() ? "—" : diets,
                number(recipe.getCaloriesPerServing()), number(recipe.getProteinGramsPerServing()),
                number(recipe.getCarbsGramsPerServing()), number(recipe.getFatGramsPerServing()),
                recipe.getMissingIngredients(), recipe.getCaloriesPerServing(), recipe.getProteinGramsPerServing()));
        }
        String message = rows.isEmpty() ? "No recipes match these conditions. Try relaxing a filter."
            : rows.size() + " matching recipe" + (rows.size() == 1 ? "" : "s") + " returned. Nutrition is per serving.";
        if (!outputData.getPantryIngredients().isEmpty()) {
            message += " Required ingredients: " + String.join(", ", outputData.getPantryIngredients()) + ".";
        }
        viewModel.showResults(rows, message);
    }

    @Override
    public void prepareFailView(String message) {
        viewModel.showError(message == null || message.isBlank() ? "Could not filter recipes. Please try again." : message);
    }

    private String number(Double value) {
        if (value == null || !Double.isFinite(value) || value < 0) return "—";
        return new DecimalFormat("0.#", DecimalFormatSymbols.getInstance(Locale.ROOT)).format(value);
    }
}

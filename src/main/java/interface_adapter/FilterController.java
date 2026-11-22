package interface_adapter;

import entity.Recipe;
import usecase.RecipeQuery;
import usecase.filter.FilterInputBoundary;
import java.util.List;

public final class FilterController {
    private final FilterInputBoundary input;
    public FilterController(FilterInputBoundary input) { this.input = input; }
    public List<Recipe> filter(RecipeQuery query) { return input.filter(query); }
}

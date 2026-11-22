package usecase.filter;

import entity.Recipe;
import usecase.RecipeQuery;
import java.util.List;

public interface FilterInputBoundary {
    List<Recipe> filter(RecipeQuery query);
}

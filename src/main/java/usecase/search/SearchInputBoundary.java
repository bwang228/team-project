package usecase.search;

import entity.Recipe;
import java.util.List;

public interface SearchInputBoundary {
    List<Recipe> searchByIngredients(List<String> pantryIngredients);
    Recipe getRecipe(String recipeId);
    List<String> missingIngredients(Recipe recipe, List<String> pantryIngredients);
}

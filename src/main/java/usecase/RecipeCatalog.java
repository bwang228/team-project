package usecase;

import entity.Recipe;
import java.util.List;
import java.util.Optional;

/** Shared synchronous gateway. Both searches return the same Recipe type; UC3/UC4 resolve its ID here.
 * Network implementations must be called off Swing's EDT. Failures throw RecipeDataAccessException;
 * invalid inputs throw IllegalArgumentException. Missing nutrition is null; missing steps are empty.
 */
public interface RecipeCatalog {
    List<Recipe> searchByIngredients(List<String> pantryIngredients);
    List<Recipe> searchFiltered(RecipeQuery query);
    Optional<Recipe> findById(String recipeId);
}

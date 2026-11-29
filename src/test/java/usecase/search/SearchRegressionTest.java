package usecase.search;

import entity.*;
import org.junit.jupiter.api.Test;
import usecase.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class SearchRegressionTest {
    private Recipe recipe(String id, String... ingredients) {
        List<Ingredient> list = new ArrayList<>();
        for (String ingredient : ingredients) list.add(new Ingredient(ingredient, 1, "pc"));
        return new Recipe(id, id, list, List.of("Cook."), null, Set.of(), 1);
    }

    @Test void uc1StillNormalizesRanksAndReportsMissingIngredients() {
        Recipe moreMissing = recipe("spoonacular:1", "Rice", "Egg", "Carrot");
        Recipe fewerMissing = recipe("spoonacular:2", " Rice ", "Egg", " egg ");
        RecipeCatalog catalog = new RecipeCatalog() {
            @Override public List<Recipe> searchByIngredients(List<String> ingredients) {
                assertEquals(Set.of("rice"), Set.copyOf(ingredients));
                return List.of(moreMissing, fewerMissing);
            }
            @Override public List<Recipe> searchFiltered(RecipeQuery query) { throw new AssertionError("UC1 must keep its own search"); }
            @Override public Optional<Recipe> findById(String id) { return Optional.of(fewerMissing); }
        };
        SearchInteractor uc1 = new SearchInteractor(catalog);
        assertEquals(List.of(fewerMissing, moreMissing), uc1.searchByIngredients(List.of(" RICE ", "rice")));
        assertEquals(List.of("Egg"), uc1.missingIngredients(fewerMissing, List.of("rice")));
        assertSame(fewerMissing, uc1.getRecipe("spoonacular:2"));
        assertThrows(IllegalArgumentException.class, () -> uc1.searchByIngredients(List.of(" ")));
    }
}

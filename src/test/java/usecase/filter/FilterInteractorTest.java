package usecase.filter;

import entity.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import usecase.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class FilterInteractorTest {
    private final FakeCatalog catalog = new FakeCatalog();
    private final RecordingOutput output = new RecordingOutput();
    private final FilterInteractor interactor = new FilterInteractor(catalog, output);

    @BeforeEach void setup() {
        catalog.results = List.of(new Recipe("spoonacular:123", "Salad", List.of(), List.of(),
            new NutritionInfo(400, 30, 45, 10), Set.of("Vegetarian"), 2));
    }

    @Test void dietOnlySearchHasNoPantryOrNutritionalBounds() {
        interactor.filter(new FilterInputData(Set.of("Vegetarian", "Dairy-free"), null, null));
        assertEquals(Set.of("vegetarian", "dairy free"), catalog.query.getDietaryTags());
        assertTrue(catalog.query.getIngredients().isEmpty());
        assertNull(catalog.query.getMaxCaloriesPerServing());
        assertNull(catalog.query.getMinProteinGramsPerServing());
        assertNull(output.error);
    }

    @Test void nutritionOnlyAndCombinedSearchesPreserveBounds() {
        for (Set<String> tags : List.of(Set.<String>of(), Set.of("Vegan", "Gluten-free"))) {
            interactor.filter(new FilterInputData(tags, 600.0, 20.0));
            assertTrue(catalog.query.getIngredients().isEmpty());
            assertEquals(600.0, catalog.query.getMaxCaloriesPerServing());
            assertEquals(20.0, catalog.query.getMinProteinGramsPerServing());
            assertEquals(1, output.success.getRecipes().size());
        }
    }

    @Test void mapsPerServingNutritionWithoutDividingAgain() {
        interactor.filter(new FilterInputData(Set.of("Vegetarian"), null, null));
        FilterRecipeData recipe = output.success.getRecipes().get(0);
        assertEquals("spoonacular:123", recipe.getRecipeId());
        assertEquals("Salad", recipe.getTitle());
        assertEquals(400.0, recipe.getCaloriesPerServing());
        assertEquals(30.0, recipe.getProteinGramsPerServing());
        assertEquals(45.0, recipe.getCarbsGramsPerServing());
        assertEquals(10.0, recipe.getFatGramsPerServing());
    }

    @Test void unknownNutritionStaysUnknown() {
        catalog.results = List.of(new Recipe("spoonacular:1", "Soup", List.of(), List.of(), null, Set.of(), 0));
        interactor.filter(new FilterInputData(Set.of("Vegetarian"), null, null));
        FilterRecipeData recipe = output.success.getRecipes().get(0);
        assertNull(recipe.getCaloriesPerServing()); assertNull(recipe.getProteinGramsPerServing());
        assertNull(recipe.getCarbsGramsPerServing()); assertNull(recipe.getFatGramsPerServing());
    }

    @Test void emptySearchIsSuccess() {
        catalog.results = List.of();
        interactor.filter(new FilterInputData(Set.of("Vegan"), null, null));
        assertTrue(output.success.getRecipes().isEmpty()); assertNull(output.error);
    }

    @Test void highProteinUsesStricterOfPresetAndEnteredMinimum() {
        for (Double entered : Arrays.asList(null, 10.0, 40.0)) {
            interactor.filter(new FilterInputData(Set.of("High protein"), null, entered));
            assertEquals(entered != null && entered > 25 ? entered : 25.0, catalog.query.getMinProteinGramsPerServing());
        }
    }

    @Test void zeroBoundsAreValid() {
        interactor.filter(new FilterInputData(Set.of(), 0.0, 0.0));
        assertEquals(0.0, catalog.query.getMaxCaloriesPerServing());
        assertEquals(0.0, catalog.query.getMinProteinGramsPerServing());
    }

    @Test void missingConditionsAreRejectedBeforeApiCall() {
        interactor.filter(new FilterInputData(Set.of("Any diet"), null, null));
        assertEquals(0, catalog.calls); assertNotNull(output.error); assertNull(output.success);
    }

    @Test void nullInputIsPresentedAsFailure() {
        interactor.filter(null);
        assertEquals(0, catalog.calls); assertNotNull(output.error);
    }

    @ParameterizedTest @ValueSource(doubles = {-1, Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY})
    void invalidBoundsNeverCallApi(double invalid) {
        interactor.filter(new FilterInputData(Set.of(), invalid, null));
        assertNotNull(output.error); assertEquals(0, catalog.calls);
        interactor.filter(new FilterInputData(Set.of(), null, invalid));
        assertNotNull(output.error); assertEquals(0, catalog.calls);
    }

    @ParameterizedTest @ValueSource(strings = {"", "unknown", "keto"})
    void unsupportedTagsAreRejectedBeforeApiCall(String tag) {
        interactor.filter(new FilterInputData(Set.of(tag), null, null));
        assertNotNull(output.error); assertEquals(0, catalog.calls);
    }

    @Test void providerFailureIsNotPresentedAsEmptySuccess() {
        catalog.failure = new RecipeDataAccessException(RecipeDataAccessException.Reason.QUOTA_EXCEEDED, 402, "Quota exhausted");
        interactor.filter(new FilterInputData(Set.of("Vegan"), null, null));
        assertEquals("Quota exhausted", output.error); assertNull(output.success);
    }

    @Test void combinedModeUsesIngredientsAndMatchesUc1MissingRules() {
        Recipe recipe = new Recipe("spoonacular:99", "Rice and Egg", List.of(
            new Ingredient("Rice", 1, "cup"), new Ingredient("Egg", 1, "pc"),
            new Ingredient(" egg ", 1, "pc")), List.of(), null, Set.of(), 1);
        catalog.results = List.of(recipe);
        interactor.filter(new FilterInputData(Set.of("Dairy-free"), 600.0, 20.0,
            true, List.of(" RICE ", "rice", " ")));
        assertEquals(List.of("rice"), catalog.query.getIngredients());
        assertEquals(Set.of("dairy free"), catalog.query.getDietaryTags());
        assertEquals(List.of("rice"), output.success.getPantryIngredients());
        assertEquals(List.of("Egg"), output.success.getRecipes().get(0).getMissingIngredients());
        assertEquals(new usecase.search.SearchInteractor(catalog).missingIngredients(recipe, List.of(" RICE ")),
            output.success.getRecipes().get(0).getMissingIngredients());
    }

    @Test void uncheckedModeIgnoresSuppliedPantryAndDoesNotAssessMissingIngredients() {
        interactor.filter(new FilterInputData(Set.of("Vegan"), null, null, false, List.of("chicken")));
        assertTrue(catalog.query.getIngredients().isEmpty());
        assertTrue(output.success.getPantryIngredients().isEmpty());
        assertNull(output.success.getRecipes().get(0).getMissingIngredients());
    }

    @Test void selectedButEmptyPantryFailsBeforeApiCall() {
        interactor.filter(new FilterInputData(Set.of("Vegan"), null, null, true, List.of(" ")));
        assertEquals(0, catalog.calls);
        assertTrue(output.error.contains("Enter ingredients in Search"));
        assertNull(output.success);
    }

    @Test void pantrySnapshotDoesNotChangeWhenOriginalListIsEdited() {
        List<String> original = new ArrayList<>(List.of("rice"));
        FilterInputData data = new FilterInputData(Set.of("Vegan"), null, null, true, original);
        original.clear(); original.add("chicken");
        interactor.filter(data);
        assertEquals(List.of("rice"), catalog.query.getIngredients());
        assertEquals(List.of("rice"), output.success.getPantryIngredients());
        assertThrows(UnsupportedOperationException.class, () -> output.success.getPantryIngredients().add("egg"));
    }

    private static final class FakeCatalog implements RecipeCatalog {
        RecipeQuery query; List<Recipe> results; RuntimeException failure; int calls;
        @Override public List<Recipe> searchFiltered(RecipeQuery query) {
            calls++; this.query = query; if (failure != null) throw failure; return results;
        }
        @Override public List<Recipe> searchByIngredients(List<String> pantry) { throw new AssertionError("UC2 must not call UC1 search"); }
        @Override public Optional<Recipe> findById(String id) { throw new AssertionError("UC2 filter must not issue per-result lookups"); }
    }
    private static final class RecordingOutput implements FilterOutputBoundary {
        FilterOutputData success; String error;
        @Override public void prepareSuccessView(FilterOutputData data) { success = data; }
        @Override public void prepareFailView(String message) { error = message; }
    }
}

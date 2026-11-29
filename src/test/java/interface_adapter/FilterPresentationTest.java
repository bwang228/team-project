package interface_adapter;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import usecase.filter.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;
import static org.junit.jupiter.api.Assertions.*;

class FilterPresentationTest {
    private final FilterViewModel model = new FilterViewModel();
    private final FilterPresenter presenter = new FilterPresenter(model);

    @Test void presenterFormatsUnknownValuesAndPreservesZero() {
        presenter.prepareSuccessView(new FilterOutputData(List.of(new FilterRecipeData("spoonacular:1", "Salad",
            Set.of("Vegan", "Dairy-free"), null, 0.0, 42.25, 10.0))));
        var state = model.getState(); var row = state.getRows().get(0);
        assertEquals(FilterViewModel.Status.SUCCESS, state.getStatus());
        assertEquals("spoonacular:1", row.getRecipeId());
        assertEquals("Dairy-free, Vegan", row.getDietaryTags());
        assertEquals("—", row.getCalories()); assertEquals("0", row.getProtein());
        assertEquals("42.2", row.getCarbs()); assertEquals("10", row.getFat());
        assertTrue(state.getMessage().contains("per serving"));
    }

    @Test void emptyResultsAndErrorsAreDistinctAndOldRowsAreCleared() {
        presenter.prepareSuccessView(new FilterOutputData(List.of()));
        assertEquals(FilterViewModel.Status.SUCCESS, model.getState().getStatus());
        assertTrue(model.getState().getMessage().contains("No recipes"));
        presenter.prepareFailView("Quota exhausted");
        assertEquals(FilterViewModel.Status.ERROR, model.getState().getStatus());
        assertTrue(model.getState().getRows().isEmpty());
        assertEquals("Quota exhausted", model.getState().getMessage());
    }

    @Test void controllerParsesTextAndBlankLimits() {
        var captured = new AtomicReference<FilterInputData>();
        FilterController controller = new FilterController(captured::set, presenter);
        controller.filter(Set.of("Vegan"), " 600.5 ", "");
        assertEquals(Set.of("Vegan"), captured.get().getDietaryTags());
        assertEquals(600.5, captured.get().getMaxCaloriesPerServing());
        assertNull(captured.get().getMinProteinGramsPerServing());
    }

    @Test void presenterPreservesKnownMissingIngredientsAndSearchSnapshot() {
        presenter.prepareSuccessView(new FilterOutputData(List.of(new FilterRecipeData("spoonacular:1", "Rice",
            Set.of(), null, null, null, null, List.of("Egg"))), List.of("rice")));
        assertEquals(List.of("Egg"), model.getState().getRows().get(0).getMissingIngredients());
        assertTrue(model.getState().getMessage().contains("Required ingredients: rice"));
    }

    @Test void controllerPassesTheSelectedModeAndCopiesIngredients() {
        var captured = new AtomicReference<FilterInputData>();
        FilterController controller = new FilterController(captured::set, presenter);
        List<String> pantry = new ArrayList<>(List.of("rice"));
        controller.filter(Set.of("Vegan"), "600", "20", true, pantry);
        pantry.clear();
        assertTrue(captured.get().isUsingPantryIngredients());
        assertEquals(List.of("rice"), captured.get().getPantryIngredients());
        assertEquals(600.0, captured.get().getMaxCaloriesPerServing());
    }

    @ParameterizedTest @ValueSource(strings = {"abc", "20g", "1,000"})
    void badTextNeverReachesInteractor(String text) {
        FilterController controller = new FilterController(data -> fail("Invalid text reached interactor"), presenter);
        controller.filter(Set.of("Vegan"), text, "");
        assertEquals(FilterViewModel.Status.ERROR, model.getState().getStatus());
    }
}

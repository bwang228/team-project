package view;

import entity.NutritionInfo;
import entity.Recipe;
import interface_adapter.FilterPresenter;
import interface_adapter.FilterViewModel;
import org.junit.jupiter.api.Test;
import usecase.filter.FilterOutputData;
import usecase.filter.FilterRecipeData;

import javax.swing.*;
import java.awt.*;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class Uc2ResultsSortingTest {
    @Test void sortsNumbersInBothDirectionsWithUnknownValuesAlwaysLast() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            ResultsView view = new ResultsView(recipe -> {}, recipe -> {});
            view.showFilteredResults(state(
                row("a", 400.0, 20.0), row("unknown", null, null),
                row("b", 100.0, 100.0), row("c", 20.0, 0.0)));

            choose(view, "Protein: high to low");
            assertOrder(view, "b", "a", "c", "unknown");
            choose(view, "Protein: low to high");
            assertOrder(view, "c", "a", "b", "unknown");
            choose(view, "Calories: low to high");
            assertOrder(view, "c", "b", "a", "unknown");
            choose(view, "Calories: high to low");
            assertOrder(view, "a", "b", "c", "unknown");
            choose(view, "Default order");
            assertOrder(view, "a", "unknown", "b", "c");
        });
    }

    @Test void usesUnroundedValuesAndPreservesCatalogOrderForTies() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            ResultsView view = new ResultsView(recipe -> {}, recipe -> {});
            FilterViewModel.State state = state(row("higher", 100.04, 20.04),
                row("lower", 100.01, 20.01), row("equal", 100.01, 20.01));
            assertEquals(state.getRows().get(0).getProtein(), state.getRows().get(1).getProtein());
            view.showFilteredResults(state);
            choose(view, "Protein: low to high");
            assertOrder(view, "lower", "equal", "higher");
            choose(view, "Calories: low to high");
            assertOrder(view, "lower", "equal", "higher");
            // Sorting the view must not mutate the shared snapshot.
            assertEquals("higher", state.getRows().get(0).getTitle());
        });
    }

    @Test void selectionAndBothActionsStillReferToTheCorrectRecipeAfterSorting() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            AtomicReference<String> details = new AtomicReference<>();
            AtomicReference<String> plan = new AtomicReference<>();
            ResultsView view = new ResultsView(recipe -> fail("UC1 callback"), recipe -> fail("UC1 callback"),
                details::set, plan::set);
            view.showFilteredResults(state(row("a", 400.0, 20.0), row("b", 100.0, 100.0)));
            JTable table = component(view, JTable.class);
            table.setRowSelectionInterval(0, 0);
            choose(view, "Protein: high to low");
            assertEquals(1, table.getSelectedRow());
            click(view, "View recipe & instructions");
            click(view, "Add to meal planner");
            assertEquals("id:a", details.get());
            assertEquals("id:a", plan.get());

            table.setRowSelectionInterval(0, 0);
            click(view, "View recipe & instructions");
            click(view, "Add to meal planner");
            assertEquals("id:b", details.get());
            assertEquals("id:b", plan.get());
        });
    }

    @Test void uc1KeepsItsOrderAndCallbacksAndDoesNotShowSortingControls() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            AtomicReference<Recipe> details = new AtomicReference<>();
            AtomicReference<Recipe> plan = new AtomicReference<>();
            ResultsView view = new ResultsView(details::set, plan::set);
            view.showFilteredResults(state(row("a", 400.0, 20.0), row("b", 100.0, 100.0)));
            choose(view, "Protein: high to low");

            Recipe first = new Recipe("uc1:first", "First", List.of(), List.of(),
                new NutritionInfo(400, 20, 0, 0), Set.of(), 1);
            Recipe second = new Recipe("uc1:second", "Second", List.of(), List.of(),
                new NutritionInfo(100, 100, 0, 0), Set.of(), 1);
            view.showSearchResults(List.of(first, second), Map.of(first, List.of(), second, List.of("egg")));
            assertFalse(component(view, JComboBox.class).getParent().isVisible());
            assertOrder(view, "First", "Second");
            JTable table = component(view, JTable.class);
            table.setRowSelectionInterval(0, 0);
            click(view, "View recipe & instructions");
            click(view, "Add to meal planner");
            assertSame(first, details.get());
            assertSame(first, plan.get());
            assertEquals(0L, table.getValueAt(0, 4));
            assertEquals(1L, table.getValueAt(1, 4));

            view.showRecipes(List.of(second, first), List.of());
            assertOrder(view, "Second", "First");
            assertFalse(component(view, JComboBox.class).getParent().isVisible());
        });
    }

    @Test void newResultsResetToDefaultAndEmptyResultsDisableSorting() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            ResultsView view = new ResultsView(recipe -> {}, recipe -> {});
            view.showFilteredResults(state(row("a", 400.0, 20.0), row("b", 100.0, 100.0)));
            choose(view, "Calories: low to high");
            view.showFilteredResults(state(row("c", 300.0, 10.0), row("d", 100.0, 30.0)));
            JComboBox<?> sort = component(view, JComboBox.class);
            assertTrue(sort.getParent().isVisible());
            assertEquals("Default order", sort.getSelectedItem().toString());
            assertOrder(view, "c", "d");
            view.setRecipeLoading(true);
            assertFalse(sort.isEnabled());
            view.setRecipeLoading(false);
            assertTrue(sort.isEnabled());
            view.showFilteredResults(state());
            assertEquals(0, component(view, JTable.class).getRowCount());
            assertFalse(sort.isEnabled());
        });
    }

    private static FilterRecipeData row(String name, Double calories, Double protein) {
        return new FilterRecipeData("id:" + name, name, Set.of(), calories, protein, null, null);
    }

    private static FilterViewModel.State state(FilterRecipeData... rows) {
        FilterViewModel model = new FilterViewModel();
        new FilterPresenter(model).prepareSuccessView(new FilterOutputData(List.of(rows)));
        return model.getState();
    }

    private static void choose(ResultsView view, String label) {
        JComboBox<?> sort = component(view, JComboBox.class);
        for (int index = 0; index < sort.getItemCount(); index++) {
            if (label.equals(sort.getItemAt(index).toString())) {
                sort.setSelectedIndex(index);
                return;
            }
        }
        fail("Missing sort option: " + label);
    }

    private static void assertOrder(ResultsView view, String... titles) {
        JTable table = component(view, JTable.class);
        assertEquals(titles.length, table.getRowCount());
        for (int index = 0; index < titles.length; index++) assertEquals(titles[index], table.getValueAt(index, 0));
    }

    private static void click(Container parent, String label) {
        for (Component child : parent.getComponents()) {
            if (child instanceof JButton && label.equals(((JButton) child).getText())) {
                ((JButton) child).doClick();
                return;
            }
            if (child instanceof Container && hasButton((Container) child, label)) {
                click((Container) child, label);
                return;
            }
        }
        fail("Missing button: " + label);
    }

    private static boolean hasButton(Container parent, String label) {
        for (Component child : parent.getComponents()) {
            if (child instanceof JButton && label.equals(((JButton) child).getText())) return true;
            if (child instanceof Container && hasButton((Container) child, label)) return true;
        }
        return false;
    }

    private static <T extends Component> T component(Container parent, Class<T> type) {
        for (Component child : parent.getComponents()) {
            if (type.isInstance(child)) return type.cast(child);
            if (child instanceof Container) {
                T nested = component((Container) child, type);
                if (nested != null) return nested;
            }
        }
        return null;
    }
}

package view;

import entity.*;
import interface_adapter.*;
import org.junit.jupiter.api.Test;
import usecase.*;
import usecase.filter.*;

import javax.swing.*;
import java.awt.*;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.*;
import java.util.function.Predicate;
import static org.junit.jupiter.api.Assertions.*;

class Uc2SharedViewsTest {
    private Recipe recipe() {
        return new Recipe("spoonacular:123", "Salad", List.of(new Ingredient("tomato", 2, "pcs")),
            List.of("Chop tomato."), new NutritionInfo(400, 30, 45, 10), Set.of("Vegetarian"), 2);
    }

    @Test void sharedResultsSwitchBetweenUc1ObjectsAndUc2Ids() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            Recipe recipe = recipe();
            var uc1Detail = new AtomicReference<Recipe>();
            var uc1Plan = new AtomicReference<Recipe>();
            var uc2Detail = new AtomicReference<String>();
            var uc2Plan = new AtomicReference<String>();
            ResultsView view = new ResultsView(uc1Detail::set, uc1Plan::set, uc2Detail::set, uc2Plan::set);
            JTable table = find(view, JTable.class, component -> true);
            view.showSearchResults(List.of(recipe), Map.of(recipe, List.of("tomato")));
            table.setRowSelectionInterval(0, 0);
            find(view, JButton.class, button -> button.getText().equals("View recipe & instructions")).doClick();
            find(view, JButton.class, button -> button.getText().equals("Add to meal planner")).doClick();
            assertSame(recipe, uc1Detail.get()); assertSame(recipe, uc1Plan.get());
            assertEquals(1L, table.getValueAt(0, 4));

            FilterViewModel model = new FilterViewModel();
            new FilterPresenter(model).prepareSuccessView(new FilterOutputData(List.of(
                new FilterRecipeData(recipe.getId(), recipe.getTitle(), Set.of(), null, 0.0, null, null))));
            view.showFilteredResults(model.getState());
            table.setRowSelectionInterval(0, 0);
            assertEquals("—", table.getValueAt(0, 4));
            assertEquals("—", table.getValueAt(0, 2)); assertEquals("0", table.getValueAt(0, 3));
            find(view, JButton.class, button -> button.getText().equals("View recipe & instructions")).doClick();
            find(view, JButton.class, button -> button.getText().equals("Add to meal planner")).doClick();
            assertEquals(recipe.getId(), uc2Detail.get()); assertEquals(recipe.getId(), uc2Plan.get());
            view.showSearchResults(List.of(recipe), Map.of(recipe, List.of()));
            assertEquals(0L, table.getValueAt(0, 4));
        });
    }

    @Test void detailsDoNotInventMissingIngredientsForUc2() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            DetailsView view = new DetailsView(kind -> {}, recipe -> {});
            JTextArea text = find(view, JTextArea.class, component -> true);
            view.showRecipeWithMissingIngredients(recipe(), List.of("tomato"));
            assertTrue(text.getText().contains("Missing from pantry"));
            view.showRecipeWithoutPantry(recipe());
            assertFalse(text.getText().contains("Missing from pantry"));
            assertTrue(text.getText().contains("Chop tomato."));
            assertTrue(text.getText().contains("protein 30.0"));
        });
    }

    @Test void plannerAcceptsRealRecipeAndDoesNotDuplicateIt() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            PlannerView view = new PlannerView(kind -> {});
            JComboBox<?> recipes = find(view, JComboBox.class,
                combo -> combo.getItemCount() == 0 || combo.getItemAt(0) instanceof Recipe);
            int original = recipes.getItemCount();
            view.selectRecipe(recipe()); view.selectRecipe(recipe());
            assertEquals(original + 1, recipes.getItemCount());
            assertEquals("spoonacular:123", ((Recipe) recipes.getSelectedItem()).getId());
        });
    }

    @Test void searchOnlyContainsIngredientsAndKeepsItsSearchAction() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            AtomicReference<List<String>> submitted = new AtomicReference<>();
            SearchView view = new SearchView(search -> submitted.set(search.getPantryIngredients()));
            assertNull(findOrNull(view, JCheckBox.class, checkbox -> true));
            JTextField pantry = find(view, JTextField.class, field -> true);
            pantry.setText("rice, egg");
            find(view, JButton.class, button -> button.getText().equals("Find recipes")).doClick();
            assertEquals(List.of("rice", "egg"), submitted.get());
        });
    }

    @Test void standalonePanelFiltersInBackgroundAndUpdatesState() throws Exception {
        FilterViewModel model = new FilterViewModel();
        FilterPresenter presenter = new FilterPresenter(model);
        AtomicReference<RecipeQuery> query = new AtomicReference<>();
        AtomicBoolean offEdt = new AtomicBoolean();
        RecipeCatalog catalog = new RecipeCatalog() {
            @Override public List<Recipe> searchFiltered(RecipeQuery input) {
                offEdt.set(!SwingUtilities.isEventDispatchThread()); query.set(input); return List.of(recipe());
            }
            @Override public List<Recipe> searchByIngredients(List<String> pantry) { throw new AssertionError(); }
            @Override public Optional<Recipe> findById(String id) { throw new AssertionError(); }
        };
        FilterController controller = new FilterController(new FilterInteractor(catalog, presenter), presenter);
        CountDownLatch completed = new CountDownLatch(1);
        AtomicReference<FilterPanel> panel = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> {
            panel.set(new FilterPanel(controller, model));
            model.addPropertyChangeListener(event -> {
                if (((FilterViewModel.State) event.getNewValue()).getStatus() == FilterViewModel.Status.SUCCESS) completed.countDown();
            });
            panel.get().searchWithConditions(Set.of("Vegan", "Dairy-free"), "600", "30");
        });
        assertTrue(completed.await(5, TimeUnit.SECONDS), "Filtering did not finish");
        SwingUtilities.invokeAndWait(() -> {
            assertEquals(FilterViewModel.Status.SUCCESS, model.getState().getStatus());
            assertTrue(find(panel.get(), JButton.class, button -> "filter.submit".equals(button.getName())).isEnabled());
        });
        assertTrue(offEdt.get()); assertTrue(query.get().getIngredients().isEmpty());
        assertEquals(Set.of("vegan", "dairy free"), query.get().getDietaryTags());
        assertEquals(600.0, query.get().getMaxCaloriesPerServing());
    }

    @Test void noKeyIsExplainedAndAnyDietClearsSpecificOptions() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            FilterPanel panel = new FilterPanel(null, new FilterViewModel());
            assertFalse(find(panel, JButton.class, b -> "filter.submit".equals(b.getName())).isEnabled());
            assertTrue(find(panel, JLabel.class, l -> "filter.status".equals(l.getName())).getText().contains("SPOONACULAR_API_KEY"));
            JCheckBox vegetarian = find(panel, JCheckBox.class, b -> b.getText().equals("Vegetarian"));
            JCheckBox dairy = find(panel, JCheckBox.class, b -> b.getText().equals("Dairy-free"));
            JCheckBox any = find(panel, JCheckBox.class, b -> b.getText().equals("Any diet"));
            vegetarian.doClick(); dairy.doClick();
            assertTrue(vegetarian.isSelected() && dairy.isSelected()); assertFalse(any.isSelected());
            any.doClick(); assertFalse(vegetarian.isSelected() || dairy.isSelected());
            assertTrue(any.isSelected());
        });
    }

    @Test void combinedPanelCapturesPantryAtSubmitAndKeepsResultsStable() throws Exception {
        FilterViewModel model = new FilterViewModel();
        FilterPresenter presenter = new FilterPresenter(model);
        AtomicReference<RecipeQuery> captured = new AtomicReference<>();
        AtomicReference<List<String>> pantry = new AtomicReference<>(List.of("tomato"));
        RecipeCatalog catalog = new RecipeCatalog() {
            @Override public List<Recipe> searchFiltered(RecipeQuery query) { captured.set(query); return List.of(recipe()); }
            @Override public List<Recipe> searchByIngredients(List<String> ingredients) { throw new AssertionError(); }
            @Override public Optional<Recipe> findById(String id) { throw new AssertionError(); }
        };
        FilterController controller = new FilterController(new FilterInteractor(catalog, presenter), presenter);
        CountDownLatch complete = new CountDownLatch(1);
        model.addPropertyChangeListener(event -> {
            if (((FilterViewModel.State) event.getNewValue()).getStatus() == FilterViewModel.Status.SUCCESS) complete.countDown();
        });
        SwingUtilities.invokeAndWait(() -> {
            FilterPanel panel = new FilterPanel(controller, model, pantry::get);
            JCheckBox use = find(panel, JCheckBox.class, b -> "filter.usePantry".equals(b.getName()));
            assertFalse(use.isSelected());
            use.doClick();
            panel.searchWithConditions(Set.of("Vegetarian"), "600", "20");
            pantry.set(List.of("chicken"));
        });
        assertTrue(complete.await(5, TimeUnit.SECONDS));
        assertEquals(List.of("tomato"), captured.get().getIngredients());
        assertEquals(List.of(), model.getState().getRows().get(0).getMissingIngredients());
        assertTrue(model.getState().getMessage().contains("Required ingredients: tomato"));
        SwingUtilities.invokeAndWait(() -> {
            ResultsView results = new ResultsView(r -> {}, r -> {});
            results.showFilteredResults(model.getState());
            assertEquals(0, find(results, JTable.class, t -> true).getValueAt(0, 4));
        });
    }

    @Test void independentPanelNeverReadsTheSearchIngredients() throws Exception {
        FilterViewModel model = new FilterViewModel();
        FilterPresenter presenter = new FilterPresenter(model);
        AtomicReference<FilterInputData> captured = new AtomicReference<>();
        CountDownLatch complete = new CountDownLatch(1);
        FilterController controller = new FilterController(data -> {
            captured.set(data); presenter.prepareSuccessView(new FilterOutputData(List.of()));
        }, presenter);
        model.addPropertyChangeListener(event -> {
            if (((FilterViewModel.State) event.getNewValue()).getStatus() == FilterViewModel.Status.SUCCESS) complete.countDown();
        });
        SwingUtilities.invokeAndWait(() -> {
            FilterPanel panel = new FilterPanel(controller, model, () -> { throw new AssertionError("Independent search read pantry"); });
            panel.searchWithConditions(Set.of("Vegan"), "", "");
        });
        assertTrue(complete.await(5, TimeUnit.SECONDS));
        assertFalse(captured.get().isUsingPantryIngredients());
        assertTrue(captured.get().getPantryIngredients().isEmpty());
    }

    private static <T extends Component> T find(Container parent, Class<T> type, Predicate<T> predicate) {
        T result = findOrNull(parent, type, predicate);
        assertNotNull(result, "Component missing: " + type.getSimpleName());
        return result;
    }
    private static <T extends Component> T findOrNull(Container parent, Class<T> type, Predicate<T> predicate) {
        for (Component child : parent.getComponents()) {
            if (type.isInstance(child) && predicate.test(type.cast(child))) return type.cast(child);
            if (child instanceof Container) {
                T nested = findOrNull((Container) child, type, predicate);
                if (nested != null) return nested;
            }
        }
        return null;
    }
}

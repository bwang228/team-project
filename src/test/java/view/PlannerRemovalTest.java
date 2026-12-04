package view;

import data_access.FileMealPlanRepository;
import entity.*;
import interface_adapter.PlannerController;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import usecase.*;
import usecase.planner.PlannerInteractor;

import javax.swing.*;
import java.awt.*;
import java.nio.file.Path;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

class PlannerRemovalTest {
    @TempDir Path directory;

    @ParameterizedTest @EnumSource(value = MealType.class, names = {"LUNCH", "DINNER"})
    void removesSavedLunchOrDinnerWhenBreakfastIsEmpty(MealType target) throws Exception {
        LocalDate monday = LocalDate.now().with(DayOfWeek.MONDAY);
        Path file = directory.resolve("plans.json");
        new FileMealPlanRepository(file).save(new MealPlan(monday.toString(), monday,
                List.of(meal(monday, target))));
        PlannerView view = open(file);
        remove(view, 0, target.ordinal() + 1);
        assertTrue(new FileMealPlanRepository(file).findById(monday.toString()).orElseThrow().getMeals().isEmpty());
        PlannerView reopened = open(file);
        SwingUtilities.invokeAndWait(() -> assertEquals("", find(reopened, JTable.class).getValueAt(0, target.ordinal() + 1)));
    }

    @ParameterizedTest @EnumSource(MealType.class)
    void removesClickedMealAfterRestartWithoutRecipeDropdownOrApi(MealType target) throws Exception {
        LocalDate monday = LocalDate.now().with(DayOfWeek.MONDAY);
        Path file = savedPlan(monday);
        PlannerView view = open(file);
        SwingUtilities.invokeAndWait(() -> assertEquals(0, find(view, JComboBox.class).getItemCount()));
        remove(view, 0, target.ordinal() + 1);

        MealPlan stored = new FileMealPlanRepository(file).findById(monday.toString()).orElseThrow();
        assertEquals(3, stored.getMeals().size());
        assertFalse(stored.getMeals().stream().anyMatch(meal ->
                meal.getDate().equals(monday) && meal.getMealType() == target));
        assertEquals(2, stored.getMeals().stream().filter(meal -> meal.getDate().equals(monday)).count());
        assertTrue(stored.getMeals().stream().anyMatch(meal -> meal.getDate().equals(monday.plusDays(1))));
        assertEquals(1, new FileMealPlanRepository(file).findById(monday.plusWeeks(1).toString())
                .orElseThrow().getMeals().size());

        PlannerView reopened = open(file);
        SwingUtilities.invokeAndWait(() -> assertEquals("", find(reopened, JTable.class).getValueAt(0, target.ordinal() + 1)));
    }

    @Test void clickingMealSynchronizesDropdownAndHighlightsOnlyThatCell() throws Exception {
        LocalDate monday = LocalDate.now().with(DayOfWeek.MONDAY);
        PlannerView view = open(savedPlan(monday));
        SwingUtilities.invokeAndWait(() -> {
            JTable table = find(view, JTable.class);
            table.changeSelection(0, 3, false, false);
            assertTrue(table.getCellSelectionEnabled());
            assertEquals(MealType.DINNER, mealTypes(view).getSelectedItem());
            assertEquals(1, table.getSelectedRowCount());
            assertEquals(1, table.getSelectedColumnCount());
        });
    }

    @Test void removalUsesClickedColumnEvenIfAssignmentDropdownIsDifferent() throws Exception {
        LocalDate monday = LocalDate.now().with(DayOfWeek.MONDAY);
        Path file = savedPlan(monday);
        PlannerView view = open(file);
        CompletableFuture<Void> complete = new CompletableFuture<>();
        SwingUtilities.invokeAndWait(() -> {
            JTable table = find(view, JTable.class);
            table.changeSelection(0, 2, false, false);
            mealTypes(view).setSelectedItem(MealType.BREAKFAST);
            awaitNextTask(view, complete);
            button(view, "Remove selected meal").doClick();
        });
        complete.get(5, TimeUnit.SECONDS);
        MealPlan stored = new FileMealPlanRepository(file).findById(monday.toString()).orElseThrow();
        assertTrue(stored.getMeals().stream().anyMatch(meal -> meal.getDate().equals(monday)
                && meal.getMealType() == MealType.BREAKFAST));
        assertFalse(stored.getMeals().stream().anyMatch(meal -> meal.getDate().equals(monday)
                && meal.getMealType() == MealType.LUNCH));
    }

    @Test void reorderedColumnsStillRemoveTheCorrectMealAndDay() throws Exception {
        LocalDate monday = LocalDate.now().with(DayOfWeek.MONDAY);
        Path file = savedPlan(monday);
        PlannerView view = open(file);
        SwingUtilities.invokeAndWait(() -> find(view, JTable.class).moveColumn(2, 0));
        remove(view, 1, 0); // Lunch was moved to the first visible column.
        MealPlan stored = new FileMealPlanRepository(file).findById(monday.toString()).orElseThrow();
        assertEquals(3, stored.getMeals().size());
        assertTrue(stored.getMeals().stream().allMatch(meal -> meal.getDate().equals(monday)));
    }

    private Path savedPlan(LocalDate monday) {
        Path file = directory.resolve("plans.json");
        FileMealPlanRepository repository = new FileMealPlanRepository(file);
        repository.save(new MealPlan(monday.toString(), monday, List.of(
                meal(monday, MealType.BREAKFAST), meal(monday, MealType.LUNCH), meal(monday, MealType.DINNER),
                meal(monday.plusDays(1), MealType.LUNCH))));
        LocalDate next = monday.plusWeeks(1);
        repository.save(new MealPlan(next.toString(), next, List.of(meal(next, MealType.DINNER))));
        return file;
    }

    private static PlannedMeal meal(LocalDate date, MealType type) {
        return new PlannedMeal(date, type, "test:" + type, "Saved " + type, 2);
    }

    private static PlannerView open(Path file) throws Exception {
        RecipeCatalog noApi = new RecipeCatalog() {
            @Override public List<Recipe> searchByIngredients(List<String> ingredients) { throw new AssertionError(); }
            @Override public List<Recipe> searchFiltered(RecipeQuery query) { throw new AssertionError(); }
            @Override public Optional<Recipe> findById(String id) { throw new AssertionError("Deletion needs no recipe lookup"); }
        };
        CompletableFuture<PlannerView> complete = new CompletableFuture<>();
        SwingUtilities.invokeAndWait(() -> {
            PlannerView view = new PlannerView(new PlannerController(new PlannerInteractor(new FileMealPlanRepository(file), noApi)), kind -> {});
            button(view, "Assign to selected day").addPropertyChangeListener("enabled", event -> {
                if (Boolean.TRUE.equals(event.getNewValue())) complete.complete(view);
            });
        });
        return complete.get(5, TimeUnit.SECONDS);
    }

    private static void remove(PlannerView view, int row, int column) throws Exception {
        CompletableFuture<Void> complete = new CompletableFuture<>();
        SwingUtilities.invokeAndWait(() -> {
            find(view, JTable.class).changeSelection(row, column, false, false);
            awaitNextTask(view, complete);
            button(view, "Remove selected meal").doClick();
        });
        complete.get(5, TimeUnit.SECONDS);
    }

    private static void awaitNextTask(PlannerView view, CompletableFuture<Void> complete) {
        button(view, "Assign to selected day").addPropertyChangeListener("enabled", event -> {
            if (Boolean.TRUE.equals(event.getNewValue())) complete.complete(null);
        });
    }

    private static JComboBox<?> mealTypes(Container parent) {
        for (Component child : parent.getComponents()) {
            if (child instanceof JComboBox && ((JComboBox<?>) child).getSelectedItem() instanceof MealType) return (JComboBox<?>) child;
            if (child instanceof Container) {
                JComboBox<?> nested = mealTypes((Container) child);
                if (nested != null) return nested;
            }
        }
        return null;
    }

    private static JButton button(Container parent, String text) {
        for (Component child : parent.getComponents()) {
            if (child instanceof JButton && text.equals(((JButton) child).getText())) return (JButton) child;
            if (child instanceof Container) {
                JButton nested = button((Container) child, text);
                if (nested != null) return nested;
            }
        }
        return null;
    }

    private static <T extends Component> T find(Container parent, Class<T> type) {
        for (Component child : parent.getComponents()) {
            if (type.isInstance(child)) return type.cast(child);
            if (child instanceof Container) {
                T nested = find((Container) child, type);
                if (nested != null) return nested;
            }
        }
        return null;
    }
}

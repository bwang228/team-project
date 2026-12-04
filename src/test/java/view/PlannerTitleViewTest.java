package view;

import data_access.FileMealPlanRepository;
import entity.*;
import interface_adapter.PlannerController;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import usecase.*;
import usecase.planner.PlannerInteractor;

import javax.swing.*;
import java.awt.*;
import java.nio.file.Path;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.*;

class PlannerTitleViewTest {
    @TempDir Path directory;

    @Test void reopenedPlannerDisplaysPersistedTitleWithoutSearchHistoryOrApiRequest() throws Exception {
        LocalDate monday = LocalDate.now().with(DayOfWeek.MONDAY);
        Path file = directory.resolve("plans.json");
        new FileMealPlanRepository(file).save(new MealPlan(monday.toString(), monday, List.of(
                new PlannedMeal(monday, MealType.BREAKFAST, "test:1", "Saved tomato pasta", 2))));
        PlannerController controller = new PlannerController(new PlannerInteractor(new FileMealPlanRepository(file),
                catalog(id -> { throw new AssertionError("Saved names should not require the API"); })));
        PlannerView view = open(controller);
        SwingUtilities.invokeAndWait(() -> {
            assertEquals("Saved tomato pasta (2 servings)", find(view, JTable.class).getValueAt(0, 1));
            assertEquals(0, find(view, JComboBox.class).getItemCount(), "No previous search history is loaded");
        });
    }

    @Test void legacyLookupRunsOffTheEdtAndDisplaysTheResolvedTitle() throws Exception {
        LocalDate monday = LocalDate.now().with(DayOfWeek.MONDAY);
        Path file = directory.resolve("plans.json");
        new FileMealPlanRepository(file).save(new MealPlan(monday.toString(), monday, List.of(
                new PlannedMeal(monday, MealType.LUNCH, "test:1", 3))));
        AtomicBoolean offEdt = new AtomicBoolean();
        PlannerController controller = new PlannerController(new PlannerInteractor(new FileMealPlanRepository(file),
                catalog(id -> {
                    offEdt.set(!SwingUtilities.isEventDispatchThread());
                    return Optional.of(new Recipe(id, "Restored salad", List.of(), List.of(), null, Set.of(), 1));
                })));
        PlannerView view = open(controller);
        SwingUtilities.invokeAndWait(() ->
                assertEquals("Restored salad (3 servings)", find(view, JTable.class).getValueAt(0, 2)));
        assertTrue(offEdt.get());
        assertEquals("Restored salad", new FileMealPlanRepository(file).findById(monday.toString())
                .orElseThrow().getMeals().get(0).getRecipeTitle());
    }

    @Test void failedLegacyLookupStillDisplaysThePlanWithItsId() throws Exception {
        LocalDate monday = LocalDate.now().with(DayOfWeek.MONDAY);
        Path file = directory.resolve("plans.json");
        new FileMealPlanRepository(file).save(new MealPlan(monday.toString(), monday, List.of(
                new PlannedMeal(monday, MealType.DINNER, "test:1", 4))));
        PlannerController controller = new PlannerController(new PlannerInteractor(new FileMealPlanRepository(file),
                catalog(id -> {
                    throw new RecipeDataAccessException(RecipeDataAccessException.Reason.NETWORK, 0, "Offline");
                })));
        PlannerView view = open(controller);
        SwingUtilities.invokeAndWait(() ->
                assertEquals("test:1 (4 servings)", find(view, JTable.class).getValueAt(0, 3)));
    }

    private static PlannerView open(PlannerController controller) throws Exception {
        CompletableFuture<PlannerView> loaded = new CompletableFuture<>();
        SwingUtilities.invokeAndWait(() -> {
            PlannerView view = new PlannerView(controller, kind -> {});
            JButton assign = button(view, "Assign to selected day");
            assign.addPropertyChangeListener("enabled", event -> {
                if (Boolean.TRUE.equals(event.getNewValue())) loaded.complete(view);
            });
        });
        return loaded.get(5, TimeUnit.SECONDS);
    }

    private static RecipeCatalog catalog(Function<String, Optional<Recipe>> lookup) {
        return new RecipeCatalog() {
            @Override public List<Recipe> searchByIngredients(List<String> ingredients) { throw new AssertionError(); }
            @Override public List<Recipe> searchFiltered(RecipeQuery query) { throw new AssertionError(); }
            @Override public Optional<Recipe> findById(String id) { return lookup.apply(id); }
        };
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

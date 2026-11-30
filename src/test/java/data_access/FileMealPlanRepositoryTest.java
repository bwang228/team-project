package data_access;

import entity.MealPlan;
import entity.MealType;
import entity.PlannedMeal;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class FileMealPlanRepositoryTest {
    @TempDir
    Path directory;
    private static final LocalDate MONDAY = LocalDate.of(2026, 11, 30);

    @Test
    void missingFileReturnsEmpty() {
        FileMealPlanRepository repository = new FileMealPlanRepository(directory.resolve("plans.json"));
        assertTrue(repository.findById(MONDAY.toString()).isEmpty());
    }

    @Test
    void savedPlanSurvivesNewRepositoryInstance() {
        Path file = directory.resolve("nested/plans.json");
        new FileMealPlanRepository(file).save(new MealPlan(MONDAY.toString(), MONDAY,
                List.of(new PlannedMeal(MONDAY.plusDays(2), MealType.DINNER, "test:1", 3))));
        MealPlan loaded = new FileMealPlanRepository(file).findById(MONDAY.toString()).orElseThrow();
        assertEquals(MONDAY.toString(), loaded.getId());
        assertEquals(MONDAY, loaded.getWeekStart());
        assertEquals(1, loaded.getMeals().size());
        PlannedMeal meal = loaded.getMeals().get(0);
        assertEquals(MONDAY.plusDays(2), meal.getDate());
        assertEquals(MealType.DINNER, meal.getMealType());
        assertEquals("test:1", meal.getRecipeId());
        assertEquals(3, meal.getServings());
    }

    @Test
    void updatingOneWeekPreservesOtherWeeks() {
        Path file = directory.resolve("plans.json");
        FileMealPlanRepository repository = new FileMealPlanRepository(file);
        LocalDate next = MONDAY.plusWeeks(1);
        repository.save(new MealPlan(MONDAY.toString(), MONDAY,
                List.of(new PlannedMeal(MONDAY, MealType.LUNCH, "test:1", 1))));
        repository.save(new MealPlan(next.toString(), next,
                List.of(new PlannedMeal(next, MealType.DINNER, "test:2", 2))));
        repository.save(new MealPlan(MONDAY.toString(), MONDAY, List.of()));
        FileMealPlanRepository reopened = new FileMealPlanRepository(file);
        assertTrue(reopened.findById(MONDAY.toString()).orElseThrow().getMeals().isEmpty());
        assertEquals("test:2", reopened.findById(next.toString()).orElseThrow().getMeals().get(0).getRecipeId());
    }

    @Test
    void malformedJsonIsNotSilentlyOverwritten() throws IOException {
        Path file = directory.resolve("plans.json");
        String invalid = "not a JSON array";
        Files.writeString(file, invalid);
        FileMealPlanRepository repository = new FileMealPlanRepository(file);
        assertThrows(IllegalStateException.class, () -> repository.findById(MONDAY.toString()));
        assertThrows(IllegalStateException.class,
                () -> repository.save(new MealPlan(MONDAY.toString(), MONDAY, List.of())));
        assertEquals(invalid, Files.readString(file));
    }
}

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
    void savedPlanSurvivesNewRepositoryInstance() throws IOException {
        Path file = directory.resolve("nested/plans.json");
        new FileMealPlanRepository(file).save(new MealPlan(MONDAY.toString(), MONDAY,
                List.of(new PlannedMeal(MONDAY.plusDays(2), MealType.DINNER, "test:1", "番茄 pasta & rice", 3))));
        MealPlan loaded = new FileMealPlanRepository(file).findById(MONDAY.toString()).orElseThrow();
        assertEquals(MONDAY.toString(), loaded.getId());
        assertEquals(MONDAY, loaded.getWeekStart());
        assertEquals(1, loaded.getMeals().size());
        PlannedMeal meal = loaded.getMeals().get(0);
        assertEquals(MONDAY.plusDays(2), meal.getDate());
        assertEquals(MealType.DINNER, meal.getMealType());
        assertEquals("test:1", meal.getRecipeId());
        assertEquals("番茄 pasta & rice", meal.getRecipeTitle());
        assertEquals(3, meal.getServings());
        assertTrue(Files.readString(file).contains("recipeTitle"));
    }

    @Test
    void legacyEntriesWithAbsentNullOrBlankTitlesRemainReadable() throws IOException {
        Path file = directory.resolve("legacy.json");
        String original = "[{\"id\":\"2026-11-30\",\"weekStart\":\"2026-11-30\",\"meals\":["
                + "{\"date\":\"2026-11-30\",\"mealType\":\"BREAKFAST\",\"recipeId\":\"test:1\",\"servings\":1},"
                + "{\"date\":\"2026-11-30\",\"mealType\":\"LUNCH\",\"recipeId\":\"test:2\",\"recipeTitle\":null,\"servings\":2},"
                + "{\"date\":\"2026-11-30\",\"mealType\":\"DINNER\",\"recipeId\":\"test:3\",\"recipeTitle\":\"  \",\"servings\":3}]}]";
        Files.writeString(file, original);
        MealPlan plan = new FileMealPlanRepository(file).findById(MONDAY.toString()).orElseThrow();
        assertEquals(3, plan.getMeals().size());
        for (int index = 0; index < 3; index++) {
            PlannedMeal meal = plan.getMeals().get(index);
            assertEquals("test:" + (index + 1), meal.getRecipeId());
            assertEquals(index + 1, meal.getServings());
            assertEquals("", meal.getRecipeTitle());
        }
        assertEquals(original, Files.readString(file));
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

package usecase.planner;

import data_access.InMemoryMealPlanRepository;
import entity.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import usecase.RecipeCatalog;
import usecase.RecipeQuery;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class PlannerInteractorTest {
    private static final LocalDate MONDAY = LocalDate.of(2026, 11, 30);
    private static final String ID = MONDAY.toString();
    private InMemoryMealPlanRepository repository;
    private PlannerInteractor planner;

    @BeforeEach
    void setUp() {
        repository = new InMemoryMealPlanRepository();
        planner = new PlannerInteractor(repository, new FakeCatalog());
    }

    @Test
    void newWeekIsEmpty() {
        MealPlan plan = planner.getPlan(ID);
        assertEquals(ID, plan.getId());
        assertEquals(MONDAY, plan.getWeekStart());
        assertTrue(plan.getMeals().isEmpty());
    }

    @Test
    void addingMealSavesAllFields() {
        planner.addRecipe(ID, "test:1", MONDAY, MealType.LUNCH, 2);
        PlannedMeal meal = repository.findById(ID).orElseThrow().getMeals().get(0);
        assertEquals(MONDAY, meal.getDate());
        assertEquals(MealType.LUNCH, meal.getMealType());
        assertEquals("test:1", meal.getRecipeId());
        assertEquals("Test recipe", meal.getRecipeTitle());
        assertEquals(2, meal.getServings());
    }

    @Test
    void replacementPreservesOtherSlots() {
        planner.addRecipe(ID, "test:1", MONDAY, MealType.LUNCH, 1);
        planner.addRecipe(ID, "test:1", MONDAY, MealType.DINNER, 1);
        planner.addRecipe(ID, "test:1", MONDAY.plusDays(1), MealType.LUNCH, 1);
        planner.addRecipe(ID, "test:2", MONDAY, MealType.LUNCH, 3);
        List<PlannedMeal> meals = planner.getPlan(ID).getMeals();
        assertEquals(3, meals.size());
        PlannedMeal replacement = meals.stream().filter(m -> m.getDate().equals(MONDAY)
                && m.getMealType() == MealType.LUNCH).findFirst().orElseThrow();
        assertEquals("test:2", replacement.getRecipeId());
        assertEquals(3, replacement.getServings());
        assertEquals(2, meals.stream().filter(m -> m.getRecipeId().equals("test:1")).count());
    }

    @Test
    void removalPreservesOtherMealsAndEmptyRemovalIsSafe() {
        planner.addRecipe(ID, "test:1", MONDAY, MealType.LUNCH, 1);
        planner.addRecipe(ID, "test:2", MONDAY, MealType.DINNER, 1);
        planner.removeRecipe(ID, MONDAY, MealType.LUNCH);
        planner.removeRecipe(ID, MONDAY, MealType.LUNCH);
        List<PlannedMeal> meals = repository.findById(ID).orElseThrow().getMeals();
        assertEquals(1, meals.size());
        assertEquals(MealType.DINNER, meals.get(0).getMealType());
    }

    @Test
    void invalidRecipeAndServingsDoNotOverwriteMeal() {
        planner.addRecipe(ID, "test:1", MONDAY, MealType.LUNCH, 1);
        assertThrows(IllegalArgumentException.class,
                () -> planner.addRecipe(ID, "missing", MONDAY, MealType.LUNCH, 1));
        assertThrows(IllegalArgumentException.class,
                () -> planner.addRecipe(ID, "test:2", MONDAY, MealType.LUNCH, 0));
        assertEquals("test:1", planner.getPlan(ID).getMeals().get(0).getRecipeId());
    }

    @Test
    void validatesWeekBoundaries() {
        planner.addRecipe(ID, "test:1", MONDAY.plusDays(6), MealType.DINNER, 1);
        assertThrows(IllegalArgumentException.class,
                () -> planner.addRecipe(ID, "test:1", MONDAY.minusDays(1), MealType.LUNCH, 1));
        assertThrows(IllegalArgumentException.class,
                () -> planner.addRecipe(ID, "test:1", MONDAY.plusDays(7), MealType.LUNCH, 1));
        assertThrows(IllegalArgumentException.class,
                () -> planner.getPlan(MONDAY.plusDays(1).toString()));
        assertEquals(1, planner.getPlan(ID).getMeals().size());
    }

    private static class FakeCatalog implements RecipeCatalog {
        @Override
        public List<Recipe> searchByIngredients(List<String> ingredients) {
            return List.of();
        }

        @Override
        public List<Recipe> searchFiltered(RecipeQuery query) {
            return List.of();
        }

        @Override
        public Optional<Recipe> findById(String id) {
            if (!Set.of("test:1", "test:2").contains(id)) {
                return Optional.empty();
            }
            return Optional.of(new Recipe(id, "Test recipe", List.of(), List.of(), null, Set.of(), 2));
        }
    }
}

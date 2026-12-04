package usecase.planner;

import data_access.FileMealPlanRepository;
import entity.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import usecase.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.*;

class PlannerTitlePersistenceTest {
    private static final LocalDate MONDAY = LocalDate.of(2026, 11, 30);
    private static final String ID = MONDAY.toString();
    @TempDir Path directory;

    @Test void newlyAssignedTitleSurvivesRestartWithoutAnotherRecipeRequest() {
        Path file = directory.resolve("plans.json");
        AtomicInteger calls = new AtomicInteger();
        PlannerInteractor planner = new PlannerInteractor(new FileMealPlanRepository(file), catalog(id -> {
            calls.incrementAndGet();
            return Optional.of(recipe(id, "Chicken & rice"));
        }));
        planner.addRecipe(ID, "test:1", MONDAY, MealType.LUNCH, 2);
        assertEquals("Chicken & rice", planner.getPlan(ID).getMeals().get(0).getRecipeTitle());
        assertEquals(1, calls.get(), "Assignment reuses the recipe already fetched for validation");

        PlannerInteractor reopened = new PlannerInteractor(new FileMealPlanRepository(file), noRequests());
        PlannedMeal restored = reopened.getPlan(ID).getMeals().get(0);
        assertEquals("Chicken & rice", restored.getRecipeTitle());
        assertEquals("test:1", restored.getRecipeId());
        assertEquals(MONDAY, restored.getDate());
        assertEquals(MealType.LUNCH, restored.getMealType());
        assertEquals(2, restored.getServings());
    }

    @Test void resolvesDuplicateLegacyIdsOnceAndPersistsTheirTitlesForNextStartup() {
        Path file = directory.resolve("plans.json");
        FileMealPlanRepository repository = new FileMealPlanRepository(file);
        repository.save(new MealPlan(ID, MONDAY, List.of(
                legacy("test:1", MealType.BREAKFAST, 1), legacy("test:1", MealType.LUNCH, 3),
                legacy("test:2", MealType.DINNER, 2))));
        AtomicInteger calls = new AtomicInteger();
        PlannerInteractor planner = new PlannerInteractor(repository, catalog(id -> {
            calls.incrementAndGet();
            return Optional.of(recipe(id, "Title " + id));
        }));
        MealPlan resolved = planner.getPlan(ID);
        assertEquals(2, calls.get());
        assertEquals(List.of("Title test:1", "Title test:1", "Title test:2"),
                resolved.getMeals().stream().map(PlannedMeal::getRecipeTitle).collect(java.util.stream.Collectors.toList()));
        assertEquals(3, resolved.getMeals().get(1).getServings());
        assertEquals(MealType.LUNCH, resolved.getMeals().get(1).getMealType());
        planner.getPlan(ID);
        assertEquals(2, calls.get());
        MealPlan reopened = new PlannerInteractor(new FileMealPlanRepository(file), noRequests()).getPlan(ID);
        assertEquals("Title test:2", reopened.getMeals().get(2).getRecipeTitle());
    }

    @Test void reusesSavedTitleForLegacyEntryWithSameIdWithoutApi() {
        FileMealPlanRepository repository = new FileMealPlanRepository(directory.resolve("plans.json"));
        repository.save(new MealPlan(ID, MONDAY, List.of(
                legacy("test:1", MealType.BREAKFAST, 1),
                new PlannedMeal(MONDAY, MealType.LUNCH, "test:1", "Saved title", 2))));
        MealPlan resolved = new PlannerInteractor(repository, noRequests()).getPlan(ID);
        assertEquals("Saved title", resolved.getMeals().get(0).getRecipeTitle());
        assertEquals("Saved title", resolved.getMeals().get(1).getRecipeTitle());
    }

    @Test void apiFailureLeavesFileUntouchedAndDoesNotRetryWhenNavigating() throws Exception {
        Path file = directory.resolve("plans.json");
        FileMealPlanRepository repository = new FileMealPlanRepository(file);
        repository.save(new MealPlan(ID, MONDAY, List.of(
                legacy("test:1", MealType.BREAKFAST, 1), legacy("test:2", MealType.DINNER, 4))));
        String original = Files.readString(file);
        AtomicInteger calls = new AtomicInteger();
        PlannerInteractor planner = new PlannerInteractor(repository, catalog(id -> {
            calls.incrementAndGet();
            throw new RecipeDataAccessException(RecipeDataAccessException.Reason.QUOTA_EXCEEDED, 402, "No quota");
        }));
        MealPlan loaded = planner.getPlan(ID);
        assertEquals(2, loaded.getMeals().size());
        assertEquals("test:2", loaded.getMeals().get(1).getRecipeId());
        assertEquals(4, loaded.getMeals().get(1).getServings());
        assertEquals("", loaded.getMeals().get(0).getRecipeTitle());
        assertEquals(original, Files.readString(file));
        planner.getPlan(ID);
        planner.getPlan(MONDAY.plusWeeks(1).toString());
        assertEquals(1, calls.get());
    }

    @Test void successfulMigrationIsSavedEvenIfALaterLookupFails() {
        Path file = directory.resolve("plans.json");
        FileMealPlanRepository repository = new FileMealPlanRepository(file);
        repository.save(new MealPlan(ID, MONDAY, List.of(
                legacy("test:1", MealType.BREAKFAST, 1), legacy("test:2", MealType.DINNER, 4))));
        LocalDate next = MONDAY.plusWeeks(1);
        repository.save(new MealPlan(next.toString(), next,
                List.of(new PlannedMeal(next, MealType.LUNCH, "test:3", "Next week's meal", 2))));
        PlannerInteractor planner = new PlannerInteractor(repository, catalog(id -> {
            if (id.equals("test:1")) return Optional.of(recipe(id, "Resolved title"));
            throw new RecipeDataAccessException(RecipeDataAccessException.Reason.NETWORK, 0, "Offline");
        }));
        MealPlan loaded = planner.getPlan(ID);
        assertEquals("Resolved title", loaded.getMeals().get(0).getRecipeTitle());
        assertEquals("", loaded.getMeals().get(1).getRecipeTitle());
        assertEquals("test:2", loaded.getMeals().get(1).getRecipeId());
        FileMealPlanRepository reopened = new FileMealPlanRepository(file);
        assertEquals("Resolved title", reopened.findById(ID).orElseThrow().getMeals().get(0).getRecipeTitle());
        assertEquals("Next week's meal", reopened.findById(next.toString()).orElseThrow().getMeals().get(0).getRecipeTitle());
    }

    @Test void unsupportedAndMissingIdsDoNotBlockOtherMealsOrGetRepeated() {
        FileMealPlanRepository repository = new FileMealPlanRepository(directory.resolve("plans.json"));
        repository.save(new MealPlan(ID, MONDAY, List.of(
                legacy("unsupported", MealType.BREAKFAST, 1), legacy("missing", MealType.LUNCH, 1),
                legacy("test:1", MealType.DINNER, 1))));
        AtomicInteger calls = new AtomicInteger();
        PlannerInteractor planner = new PlannerInteractor(repository, catalog(id -> {
            calls.incrementAndGet();
            if (id.equals("unsupported")) throw new IllegalArgumentException("Unsupported ID");
            return id.equals("missing") ? Optional.empty() : Optional.of(recipe(id, "Dinner"));
        }));
        MealPlan loaded = planner.getPlan(ID);
        assertEquals("", loaded.getMeals().get(0).getRecipeTitle());
        assertEquals("", loaded.getMeals().get(1).getRecipeTitle());
        assertEquals("Dinner", loaded.getMeals().get(2).getRecipeTitle());
        planner.getPlan(ID);
        assertEquals(3, calls.get());
    }

    @Test void deletingLegacyMealDoesNotNeedRecipeLookup() {
        FileMealPlanRepository repository = new FileMealPlanRepository(directory.resolve("plans.json"));
        repository.save(new MealPlan(ID, MONDAY, List.of(legacy("test:1", MealType.BREAKFAST, 1))));
        PlannerInteractor planner = new PlannerInteractor(repository, noRequests());
        planner.removeRecipe(ID, MONDAY, MealType.BREAKFAST);
        assertTrue(planner.getPlan(ID).getMeals().isEmpty());
    }

    private static PlannedMeal legacy(String id, MealType type, int servings) {
        return new PlannedMeal(MONDAY, type, id, servings);
    }

    private static Recipe recipe(String id, String title) {
        return new Recipe(id, title, List.of(), List.of(), null, Set.of(), 2);
    }

    private static RecipeCatalog noRequests() {
        return catalog(id -> { throw new AssertionError("Unexpected API request: " + id); });
    }

    private static RecipeCatalog catalog(Function<String, Optional<Recipe>> lookup) {
        return new RecipeCatalog() {
            @Override public List<Recipe> searchByIngredients(List<String> ingredients) { throw new AssertionError(); }
            @Override public List<Recipe> searchFiltered(RecipeQuery query) { throw new AssertionError(); }
            @Override public Optional<Recipe> findById(String id) { return lookup.apply(id); }
        };
    }
}

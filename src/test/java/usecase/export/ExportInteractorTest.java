package usecase.export;

import entity.Ingredient;
import entity.MealPlan;
import entity.MealType;
import entity.PlannedMeal;
import entity.NutritionInfo;
import entity.Recipe;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import usecase.MealPlanRepository;
import usecase.RecipeCatalog;
import usecase.RecipeQuery;

import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class ExportInteractorTest {
    @TempDir
    Path tempDir;

    private ExportInteractor exporter;
    private Map<String, Recipe> recipeStore;
    private Map<String, MealPlan> planStore;
    private int lookups;

    @BeforeEach
    void setUp() {
        recipeStore = new HashMap<>();
        planStore = new HashMap<>();
        lookups = 0;
        Recipe recipe = new Recipe(
                "recipe-1",
                "Chicken Rice",
                List.of(
                        new Ingredient("chicken", 2, "cups"),
                        new Ingredient("rice", 1, "cup")
                ),
                List.of("Cook the chicken.", "Add the rice."),
                null,
                Set.of(),
                2,
                "Test Kitchen",
                "https://example.com/recipe"
        );

        recipeStore.put(recipe.getId(), recipe);
        RecipeCatalog catalog = new RecipeCatalog() {
            @Override
            public List<Recipe> searchByIngredients(List<String> ingredients) {
                return List.of(recipe);
            }

            @Override
            public List<Recipe> searchFiltered(RecipeQuery query) {
                return List.of(recipe);
            }

            @Override
            public Optional<Recipe> findById(String id) {
                lookups++;
                return Optional.ofNullable(recipeStore.get(id));
            }
        };

        MealPlanRepository plans = new MealPlanRepository() {
            @Override
            public Optional<entity.MealPlan> findById(String id) {
                return Optional.ofNullable(planStore.get(id));
            }

            @Override
            public void save(entity.MealPlan plan) {
                planStore.put(plan.getId(), plan);
            }
        };

        exporter = new ExportInteractor(catalog, plans);
    }

    @Test
    void recipePdfContainsIngredientsInstructionsAndSource() throws Exception {
        Path file = exporter.recipePdf("recipe-1", tempDir.resolve("recipe.pdf"));
        String pdf = Files.readString(file, StandardCharsets.US_ASCII);

        assertTrue(pdf.startsWith("%PDF-1.4"));
        assertTrue(pdf.contains("Chicken Rice"));
        assertTrue(pdf.contains("2 cups chicken"));
        assertTrue(pdf.contains("Cook the chicken."));
        assertTrue(pdf.contains("Test Kitchen"));
        assertTrue(pdf.contains("https://example.com/recipe"));
    }

    @Test
    void nutritionPdfExplainsWhenNutritionIsUnavailable() throws Exception {
        Path file = exporter.nutritionPdf("recipe-1", tempDir.resolve("nutrition.pdf"));
        String pdf = Files.readString(file, StandardCharsets.US_ASCII);

        assertTrue(pdf.startsWith("%PDF-1.4"));
        assertTrue(pdf.contains("Nutrition"));
        assertTrue(pdf.contains("Nutrition information is unavailable"));
    }

    @Test
    void shoppingListPdfIncludesOnlyIngredientsMissingFromPantry() throws Exception {
        Path file = exporter.shoppingListPdf(
                "recipe-1",
                List.of(" CHICKEN "),
                tempDir.resolve("shopping-list.pdf")
        );
        String pdf = Files.readString(file, StandardCharsets.US_ASCII);

        assertTrue(pdf.startsWith("%PDF-1.4"));
        assertTrue(pdf.contains("1 cup rice"));
        assertFalse(pdf.contains("2 cups chicken"));
    }

    @Test
    void missingRecipeIsReported() {
        assertThrows(
                IllegalArgumentException.class,
                () -> exporter.recipePdf("unknown-id", tempDir.resolve("missing.pdf"))
        );
    }

    @Test
    void fileCreationFailureIsReported() throws Exception {
        Path destinationDirectory = Files.createDirectory(tempDir.resolve("blocked.pdf"));

        assertThrows(
                UncheckedIOException.class,
                () -> exporter.recipePdf("recipe-1", destinationDirectory)
        );
    }

    @Test
    void nutritionPdfIncludesFullRecipeAndPerServingValues() throws Exception {
        Recipe original = recipeStore.get("recipe-1");
        recipeStore.put("recipe-1", new Recipe(original.getId(), original.getTitle(), original.getIngredients(),
            original.getInstructions(), new NutritionInfo(400, 30, 45, 10), Set.of(), 2));
        String pdf = Files.readString(exporter.nutritionPdf("recipe-1", tempDir.resolve("nutrition.pdf")));
        assertTrue(pdf.contains("2 cups chicken"));
        assertTrue(pdf.contains("Cook the chicken."));
        assertTrue(pdf.contains("Calories: 400.0 kcal"));
        assertTrue(pdf.contains("Protein: 30.0 g"));
    }

    @Test
    void calendarUsesSavedSelectedWeekAndLooksUpEachRecipeOnce() throws Exception {
        LocalDate monday = LocalDate.of(2026, 11, 30);
        planStore.put(monday.toString(), new MealPlan(monday.toString(), monday, List.of(
            new PlannedMeal(monday.plusDays(6), MealType.DINNER, "recipe-1", 3),
            new PlannedMeal(monday, MealType.BREAKFAST, "recipe-1", 1))));
        String pdf = Files.readString(exporter.mealPlanPdf(monday.toString(), tempDir.resolve("calendar.pdf")));
        assertTrue(pdf.contains("Monday, 2026-11-30"));
        assertTrue(pdf.contains("Sunday, 2026-12-06"));
        assertTrue(pdf.contains("BREAKFAST: Chicken Rice | servings: 1"));
        assertTrue(pdf.contains("DINNER: Chicken Rice | servings: 3"));
        assertTrue(pdf.contains("LUNCH: Not planned"));
        assertEquals(1, lookups);
        assertTrue(pdf.indexOf("Monday, 2026-11-30") < pdf.indexOf("Sunday, 2026-12-06"));
    }

    @Test
    void emptySavedCalendarIncludesAllSevenDays() throws Exception {
        LocalDate monday = LocalDate.of(2026, 11, 30);
        planStore.put(monday.toString(), new MealPlan(monday.toString(), monday, List.of()));
        String pdf = Files.readString(exporter.mealPlanPdf(monday.toString(), tempDir.resolve("empty.pdf")));
        assertTrue(pdf.contains("No meals planned."));
        assertTrue(pdf.contains("Sunday, 2026-12-06"));
        assertEquals(0, lookups);
    }

    @Test
    void missingCalendarOrRecipeDoesNotOverwriteExistingFile() throws Exception {
        Path file = tempDir.resolve("existing.pdf");
        Files.writeString(file, "existing content");
        assertThrows(IllegalArgumentException.class, () -> exporter.mealPlanPdf("unknown", file));
        LocalDate monday = LocalDate.of(2026, 11, 30);
        planStore.put(monday.toString(), new MealPlan(monday.toString(), monday, List.of(
            new PlannedMeal(monday, MealType.LUNCH, "unknown-recipe", 1))));
        assertThrows(IllegalArgumentException.class, () -> exporter.mealPlanPdf(monday.toString(), file));
        assertEquals("existing content", Files.readString(file));
    }

    @Test
    void calendarFileCreationFailureIsReported() throws Exception {
        LocalDate monday = LocalDate.of(2026, 11, 30);
        planStore.put(monday.toString(), new MealPlan(monday.toString(), monday, List.of()));
        Path folder = Files.createDirectory(tempDir.resolve("calendar.pdf"));
        assertThrows(UncheckedIOException.class, () -> exporter.mealPlanPdf(monday.toString(), folder));
    }

    @Test
    void shoppingListFollowsUc1DuplicateAndBlankNameRules() throws Exception {
        recipeStore.put("duplicates", new Recipe("duplicates", "Test", List.of(
            new Ingredient(" Rice ", 1, "cup"), new Ingredient("rice", 2, "cups"),
            new Ingredient("  ", 0, "")), List.of(), null, Set.of(), 1));
        String pdf = Files.readString(exporter.shoppingListPdf("duplicates", List.of(), tempDir.resolve("list.pdf")));
        assertTrue(pdf.contains("1 cup"));
        assertFalse(pdf.contains("2 cups"));
        assertFalse(pdf.contains("(- 0 "));
    }

    @Test
    void longRecipeSpansPagesAndEscapesPdfText() throws Exception {
        recipeStore.put("long", new Recipe("long", "Soup (special) \\ recipe", List.of(),
            java.util.Collections.nCopies(120, "Mix for a long time."), null, Set.of(), 1));
        String pdf = Files.readString(exporter.recipePdf("long", tempDir.resolve("long.pdf")));
        assertTrue(pdf.contains("/Count 3"));
        assertTrue(pdf.contains("Soup \\(special\\) \\\\ recipe"));
        assertTrue(pdf.contains("120. Mix for a long time."));
        assertTrue(pdf.contains("startxref"));
    }
}

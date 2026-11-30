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

    @Test
    void calendarIcsUsesDefaultMealTimesAndSelectedDates() throws Exception {
        LocalDate monday = LocalDate.of(2026, 11, 30);
        planStore.put("week", new MealPlan("week", monday, List.of(
            new PlannedMeal(monday.plusDays(6), MealType.DINNER, "recipe-1", 3),
            new PlannedMeal(monday, MealType.LUNCH, "recipe-1", 2),
            new PlannedMeal(monday, MealType.BREAKFAST, "recipe-1", 1))));
        String ics = Files.readString(exporter.mealPlanIcs("week", tempDir.resolve("calendar.ics")));
        String unfolded = ics.replace("\r\n ", "");
        assertTrue(ics.startsWith("BEGIN:VCALENDAR\r\nVERSION:2.0\r\n"));
        assertTrue(ics.endsWith("END:VCALENDAR\r\n"));
        assertEquals(3, ics.split("BEGIN:VEVENT", -1).length - 1);
        assertTrue(ics.contains("DTSTART:20261130T080000\r\nDTEND:20261130T100000"));
        assertTrue(ics.contains("DTSTART:20261130T110000\r\nDTEND:20261130T130000"));
        assertTrue(ics.contains("DTSTART:20261206T180000\r\nDTEND:20261206T200000"));
        assertTrue(ics.indexOf("BREAKFAST: Chicken Rice") < ics.indexOf("LUNCH: Chicken Rice"));
        assertTrue(ics.indexOf("LUNCH: Chicken Rice") < ics.indexOf("DINNER: Chicken Rice"));
        assertTrue(unfolded.contains("DESCRIPTION:Servings: 3\\nSource: Test Kitchen\\nhttps://example.com/recipe"));
        assertTrue(ics.lines().anyMatch(line -> line.matches("DTSTAMP:\\d{8}T\\d{6}Z")));
        assertFalse(ics.contains("TZID"));
        assertFalse(ics.contains("VALUE=DATE"));
        assertEquals(1, lookups);
    }

    @Test
    void calendarIcsKeepsStableDistinctIdsWhenSlotRecipeChanges() throws Exception {
        LocalDate date = LocalDate.of(2026, 11, 30);
        planStore.put("week", new MealPlan("week", date, List.of(
            new PlannedMeal(date, MealType.BREAKFAST, "recipe-1", 1),
            new PlannedMeal(date, MealType.LUNCH, "recipe-1", 2))));
        String first = Files.readString(exporter.mealPlanIcs("week", tempDir.resolve("first.ics")));
        recipeStore.put("other", new Recipe("other", "Other meal", List.of(), List.of(), null, Set.of(), 1));
        planStore.put("week", new MealPlan("week", date, List.of(
            new PlannedMeal(date, MealType.BREAKFAST, "other", 3),
            new PlannedMeal(date, MealType.LUNCH, "recipe-1", 2))));
        String second = Files.readString(exporter.mealPlanIcs("week", tempDir.resolve("second.ics")));
        List<String> ids = first.lines().filter(line -> line.startsWith("UID:")).collect(java.util.stream.Collectors.toList());
        assertEquals(2, ids.stream().distinct().count());
        assertEquals(ids, second.lines().filter(line -> line.startsWith("UID:")).collect(java.util.stream.Collectors.toList()));
    }

    @Test
    void calendarIcsEscapesTextAndFoldsUnicodeWithoutSplittingCharacters() throws Exception {
        String title = "Soup, rice; \\ sauce\r\nBEGIN:VEVENT\rNoodles\n" + "鸡肉🍚".repeat(40);
        recipeStore.put("special", new Recipe("special", title, List.of(), List.of(), null, Set.of(), 1));
        LocalDate date = LocalDate.of(2026, 12, 31);
        planStore.put("special", new MealPlan("special", date, List.of(
            new PlannedMeal(date, MealType.DINNER, "special", 1))));
        byte[] bytes = Files.readAllBytes(exporter.mealPlanIcs("special", tempDir.resolve("nested/calendar.ics")));
        String ics = StandardCharsets.UTF_8.newDecoder().decode(java.nio.ByteBuffer.wrap(bytes)).toString();
        String unfolded = ics.replace("\r\n ", "");
        assertTrue(unfolded.contains("SUMMARY:DINNER: Soup\\, rice\\; \\\\ sauce\\nBEGIN:VEVENT\\nNoodles\\n" + "鸡肉🍚".repeat(40)));
        assertTrue(ics.contains("\r\n "));
        for (String line : ics.split("\r\n")) {
            assertTrue(line.getBytes(StandardCharsets.UTF_8).length <= 75);
            assertFalse(line.contains("\n"));
            assertFalse(line.contains("\r"));
        }
        assertEquals(1, unfolded.split("\r\nBEGIN:VEVENT\r\n", -1).length - 1);
        assertTrue(ics.contains("DTSTART:20261231T180000\r\nDTEND:20261231T200000"));
    }

    @Test
    void emptyCalendarIcsHasNoInventedMeals() throws Exception {
        planStore.put("empty", new MealPlan("empty", LocalDate.of(2026, 11, 30), List.of()));
        String ics = Files.readString(exporter.mealPlanIcs("empty", tempDir.resolve("empty.ics")));
        assertTrue(ics.contains("VERSION:2.0\r\n"));
        assertTrue(ics.endsWith("END:VCALENDAR\r\n"));
        assertFalse(ics.contains("BEGIN:VEVENT"));
        assertEquals(0, lookups);
    }

    @Test
    void invalidCalendarIcsDoesNotOverwriteExistingExport() throws Exception {
        Path destination = tempDir.resolve("existing.ics");
        Files.writeString(destination, "keep existing file");
        assertThrows(IllegalArgumentException.class, () -> exporter.mealPlanIcs(null, destination));
        assertThrows(IllegalArgumentException.class, () -> exporter.mealPlanIcs(" ", destination));
        assertThrows(IllegalArgumentException.class, () -> exporter.mealPlanIcs("missing", destination));
        LocalDate date = LocalDate.of(2026, 11, 30);
        planStore.put("broken", new MealPlan("broken", date, List.of(
            new PlannedMeal(date, MealType.BREAKFAST, "recipe-1", 1),
            new PlannedMeal(date, MealType.DINNER, "missing", 1))));
        assertThrows(IllegalArgumentException.class, () -> exporter.mealPlanIcs("broken", destination));
        assertEquals("keep existing file", Files.readString(destination));
    }

    @Test
    void calendarIcsReportsFileErrorsAndReplacesPreviousFile() throws Exception {
        planStore.put("empty", new MealPlan("empty", LocalDate.of(2026, 11, 30), List.of()));
        Path directory = Files.createDirectory(tempDir.resolve("folder.ics"));
        Files.writeString(directory.resolve("keep.txt"), "keep");
        assertThrows(UncheckedIOException.class, () -> exporter.mealPlanIcs("empty", directory));
        assertTrue(Files.exists(directory.resolve("keep.txt")));
        assertThrows(IllegalArgumentException.class, () -> exporter.mealPlanIcs("empty", null));
        Path existing = tempDir.resolve("replace.ics");
        Files.writeString(existing, "old file");
        exporter.mealPlanIcs("empty", existing);
        assertTrue(Files.readString(existing).startsWith("BEGIN:VCALENDAR"));
        try (java.util.stream.Stream<Path> files = Files.list(tempDir)) {
            assertFalse(files.anyMatch(file -> file.getFileName().toString().endsWith(".ics.tmp")));
        }
    }
}

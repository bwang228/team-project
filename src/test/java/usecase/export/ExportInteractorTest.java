package usecase.export;

import entity.Ingredient;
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
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class ExportInteractorTest {
    @TempDir
    Path tempDir;

    private ExportInteractor exporter;

    @BeforeEach
    void setUp() {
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
                return "recipe-1".equals(id) ? Optional.of(recipe) : Optional.empty();
            }
        };

        MealPlanRepository plans = new MealPlanRepository() {
            @Override
            public Optional<entity.MealPlan> findById(String id) {
                return Optional.empty();
            }

            @Override
            public void save(entity.MealPlan plan) {
                // Not needed for these recipe export tests.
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
}

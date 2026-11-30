package usecase.export;

import entity.Ingredient;
import entity.MealPlan;
import entity.MealType;
import entity.NutritionInfo;
import entity.PlannedMeal;
import entity.Recipe;
import usecase.MealPlanRepository;
import usecase.RecipeCatalog;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/** Creates UC4 exports using the shared recipe and meal-plan gateways. */
public final class ExportInteractor implements ExportInputBoundary {
    private final RecipeCatalog recipes;
    private final MealPlanRepository plans;

    public ExportInteractor(RecipeCatalog recipes, MealPlanRepository plans) {
        this.recipes = Objects.requireNonNull(recipes, "Recipe catalog is required.");
        this.plans = Objects.requireNonNull(plans, "Meal plan repository is required.");
    }

    @Override public Path recipePdf(String id, Path path) {
        Recipe recipe = recipe(id);
        List<String> lines = recipeLines(recipe);
        addSource(lines, recipe);
        return write(path, lines);
    }

    private static List<String> recipeLines(Recipe recipe) {
        List<String> lines = new ArrayList<>();
        lines.add(recipe.getTitle());
        lines.add("Servings: " + recipe.getServings());
        lines.add("");
        lines.add("Ingredients");
        if (recipe.getIngredients().isEmpty()) lines.add("No ingredients provided.");
        for (Ingredient ingredient : recipe.getIngredients()) lines.add("- " + ingredientText(ingredient));
        lines.add("");
        lines.add("Cooking instructions");
        if (recipe.getInstructions().isEmpty()) lines.add("Instructions are unavailable.");
        for (int i = 0; i < recipe.getInstructions().size(); i++) lines.add((i + 1) + ". " + recipe.getInstructions().get(i));
        return lines;
    }

    @Override public Path nutritionPdf(String id, Path path) {
        Recipe recipe = recipe(id);
        List<String> lines = recipeLines(recipe);
        lines.add("");
        lines.add("Serving size: 1 serving (recipe serves " + recipe.getServings() + ")");
        NutritionInfo nutrition = recipe.getNutrition();
        lines.add("");
        if (nutrition == null) lines.add("Nutrition information is unavailable for this recipe.");
        else {
            lines.add("Nutrition per serving");
            lines.add("Calories: " + nutrition.getCalories() + " kcal");
            lines.add("Protein: " + nutrition.getProteinGrams() + " g");
            lines.add("Carbohydrates: " + nutrition.getCarbsGrams() + " g");
            lines.add("Fat: " + nutrition.getFatGrams() + " g");
        }
        addSource(lines, recipe);
        return write(path, lines);
    }

    @Override public Path shoppingListPdf(String id, List<String> pantry, Path path) {
        if (pantry == null) throw new IllegalArgumentException("Pantry ingredients are required.");
        Recipe recipe = recipe(id);
        Set<String> available = pantry.stream().filter(Objects::nonNull)
            .map(name -> name.trim().toLowerCase(Locale.ROOT)).collect(Collectors.toCollection(HashSet::new));
        Set<String> seen = new HashSet<>();
        List<Ingredient> missing = recipe.getIngredients().stream()
            .filter(item -> !item.getName().trim().isEmpty())
            .filter(item -> !available.contains(item.getName().trim().toLowerCase(Locale.ROOT)))
            .filter(item -> seen.add(item.getName().trim().toLowerCase(Locale.ROOT)))
            .collect(Collectors.toList());
        List<String> lines = new ArrayList<>();
        lines.add("Shopping list - " + recipe.getTitle());
        lines.add("Missing ingredients");
        if (missing.isEmpty()) lines.add("No missing ingredients.");
        for (Ingredient ingredient : missing) lines.add("- " + ingredientText(ingredient));
        return write(path, lines);
    }

    @Override public Path mealPlanPdf(String id, Path path) {
        if (id == null || id.trim().isEmpty()) throw new IllegalArgumentException("A meal plan ID is required.");
        MealPlan plan = plans.findById(id).orElseThrow(() -> new IllegalArgumentException("Meal plan not found: " + id));
        List<String> lines = new ArrayList<>();
        lines.add("Weekly meal calendar");
        lines.add("Week starting " + plan.getWeekStart().format(DateTimeFormatter.ISO_LOCAL_DATE)
            + " to " + plan.getWeekStart().plusDays(6));
        lines.add("");
        Map<String, String> titles = new HashMap<>();
        if (plan.getMeals().isEmpty()) lines.add("No meals planned.");
        for (int day = 0; day < 7; day++) {
            LocalDate date = plan.getWeekStart().plusDays(day);
            lines.add(date.format(DateTimeFormatter.ofPattern("EEEE, yyyy-MM-dd", Locale.ENGLISH)));
            for (MealType type : MealType.values()) {
                PlannedMeal meal = plan.getMeals().stream()
                    .filter(item -> item.getDate().equals(date) && item.getMealType() == type)
                    .findFirst().orElse(null);
                if (meal == null) lines.add("  " + type + ": Not planned");
                else {
                    String title = titles.computeIfAbsent(meal.getRecipeId(), recipeId ->
                        recipes.findById(recipeId).orElseThrow(() -> new IllegalArgumentException(
                            "Recipe not found for planned meal: " + recipeId)).getTitle());
                    lines.add("  " + type + ": " + title + " | servings: " + meal.getServings());
                }
            }
            lines.add("");
        }
        return write(path, lines);
    }

    @Override public Path mealPlanIcs(String id, Path path) {
        if (id == null || id.trim().isEmpty()) throw new IllegalArgumentException("A meal plan ID is required.");
        MealPlan plan = plans.findById(id).orElseThrow(() -> new IllegalArgumentException("Meal plan not found: " + id));
        List<String> lines = new ArrayList<>(List.of("BEGIN:VCALENDAR", "VERSION:2.0",
            "PRODID:-//Smart Recipe Finder//Meal Planner//EN", "CALSCALE:GREGORIAN"));
        String timestamp = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'", Locale.ROOT)
            .withZone(ZoneOffset.UTC).format(Instant.now());
        DateTimeFormatter dateTime = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss", Locale.ROOT);
        List<PlannedMeal> meals = plan.getMeals().stream()
            .sorted(Comparator.comparing(PlannedMeal::getDate).thenComparing(PlannedMeal::getMealType))
            .collect(Collectors.toList());
        Map<String, Recipe> cachedRecipes = new HashMap<>();
        for (PlannedMeal meal : meals) {
            Recipe recipe = cachedRecipes.computeIfAbsent(meal.getRecipeId(), recipeId ->
                recipes.findById(recipeId).orElseThrow(() -> new IllegalArgumentException(
                    "Recipe not found for planned meal: " + recipeId)));
            int hour;
            switch (meal.getMealType()) {
                case BREAKFAST: hour = 8; break;
                case LUNCH: hour = 11; break;
                case DINNER: hour = 18; break;
                default: throw new IllegalArgumentException("Unknown meal type: " + meal.getMealType());
            }
            // Floating local times keep each meal at the chosen hour in the importing calendar.
            String slot = plan.getId() + "\u0000" + meal.getDate() + "\u0000" + meal.getMealType();
            String uid = UUID.nameUUIDFromBytes(slot.getBytes(StandardCharsets.UTF_8)) + "@smart-recipe-finder";
            String description = "Servings: " + meal.getServings();
            if (!recipe.getSourceName().isEmpty()) description += "\nSource: " + recipe.getSourceName();
            if (!recipe.getSourceUrl().isEmpty()) description += "\n" + recipe.getSourceUrl();
            lines.add("BEGIN:VEVENT");
            lines.add("UID:" + uid);
            lines.add("DTSTAMP:" + timestamp);
            lines.add("DTSTART:" + meal.getDate().atTime(hour, 0).format(dateTime));
            lines.add("DTEND:" + meal.getDate().atTime(hour + 2, 0).format(dateTime));
            lines.add("SUMMARY:" + IcsDocumentWriter.escapeText(meal.getMealType() + ": " + recipe.getTitle()));
            lines.add("DESCRIPTION:" + IcsDocumentWriter.escapeText(description));
            lines.add("END:VEVENT");
        }
        lines.add("END:VCALENDAR");
        try { return IcsDocumentWriter.write(path, lines); }
        catch (IOException exception) { throw new UncheckedIOException("Could not create ICS at " + path, exception); }
    }

    private Recipe recipe(String id) {
        if (id == null || id.trim().isEmpty()) throw new IllegalArgumentException("A recipe ID is required.");
        return recipes.findById(id).orElseThrow(() -> new IllegalArgumentException("Recipe not found: " + id));
    }

    private static String ingredientText(Ingredient ingredient) {
        StringBuilder text = new StringBuilder();
        double quantity = ingredient.getQuantity();
        if (!Double.isNaN(quantity) && !Double.isInfinite(quantity)) {
            text.append(quantity == Math.rint(quantity) ? String.format(Locale.ROOT, "%.0f", quantity)
                : String.format(Locale.ROOT, "%s", quantity)).append(" ");
        }
        if (!ingredient.getUnit().trim().isEmpty()) text.append(ingredient.getUnit().trim()).append(" ");
        return text.append(ingredient.getName()).toString().trim();
    }

    private static void addSource(List<String> lines, Recipe recipe) {
        if (!recipe.getSourceName().isEmpty() || !recipe.getSourceUrl().isEmpty()) {
            lines.add(""); lines.add("Source: " + recipe.getSourceName());
            if (!recipe.getSourceUrl().isEmpty()) lines.add(recipe.getSourceUrl());
        }
    }

    private static Path write(Path path, List<String> lines) {
        try { return PdfDocumentWriter.write(path, lines); }
        catch (IOException exception) { throw new UncheckedIOException("Could not create PDF at " + path, exception); }
    }
}


/** Small dependency-free PDF writer used by the export use case. */
final class PdfDocumentWriter {
    private PdfDocumentWriter() { }

    static Path write(Path destination, List<String> lines) throws IOException {
        if (destination == null) throw new IllegalArgumentException("A destination path is required.");
        Path absolute = destination.toAbsolutePath().normalize();
        if (absolute.getParent() != null) java.nio.file.Files.createDirectories(absolute.getParent());
        List<List<String>> pages = new ArrayList<>();
        List<String> page = new ArrayList<>();
        for (String source : lines) {
            String safe = (source == null ? "" : source).replaceAll("[^\\x20-\\x7E]", "?");
            while (safe.length() > 100) {
                int split = safe.lastIndexOf(' ', 100);
                if (split < 1) split = 100;
                page.add(safe.substring(0, split));
                safe = safe.substring(split).trim();
                if (page.size() >= 48) { pages.add(page); page = new ArrayList<>(); }
            }
            page.add(safe);
            if (page.size() >= 48) { pages.add(page); page = new ArrayList<>(); }
        }
        if (!page.isEmpty() || pages.isEmpty()) pages.add(page);
        int fontId = 3 + 2 * pages.size();
        List<byte[]> objects = new ArrayList<>();
        objects.add(ascii("<< /Type /Catalog /Pages 2 0 R >>"));
        StringBuilder kids = new StringBuilder();
        for (int i = 0; i < pages.size(); i++) kids.append(3 + 2 * i).append(" 0 R ");
        objects.add(ascii("<< /Type /Pages /Kids [" + kids + "] /Count " + pages.size() + " >>"));
        for (int i = 0; i < pages.size(); i++) {
            int pageId = 3 + 2 * i;
            int streamId = pageId + 1;
            objects.add(ascii("<< /Type /Page /Parent 2 0 R /MediaBox [0 0 612 792] "
                + "/Resources << /Font << /F1 " + fontId + " 0 R >> >> /Contents " + streamId + " 0 R >>"));
            StringBuilder content = new StringBuilder("BT /F1 11 Tf 50 740 Td 14 TL\n");
            for (String line : pages.get(i)) content.append('(').append(escape(line)).append(") Tj T*\n");
            content.append("ET");
            byte[] stream = ascii(content.toString());
            byte[] prefix = ascii("<< /Length " + stream.length + " >>\nstream\n");
            byte[] suffix = ascii("\nendstream");
            byte[] body = new byte[prefix.length + stream.length + suffix.length];
            System.arraycopy(prefix, 0, body, 0, prefix.length);
            System.arraycopy(stream, 0, body, prefix.length, stream.length);
            System.arraycopy(suffix, 0, body, prefix.length + stream.length, suffix.length);
            objects.add(body);
        }
        objects.add(ascii("<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>"));
        java.io.ByteArrayOutputStream pdf = new java.io.ByteArrayOutputStream();
        pdf.write(ascii("%PDF-1.4\n"));
        List<Integer> offsets = new ArrayList<>();
        for (int i = 0; i < objects.size(); i++) {
            offsets.add(pdf.size());
            pdf.write(ascii((i + 1) + " 0 obj\n"));
            pdf.write(objects.get(i));
            pdf.write(ascii("\nendobj\n"));
        }
        int xref = pdf.size();
        pdf.write(ascii("xref\n0 " + (objects.size() + 1) + "\n0000000000 65535 f \n"));
        for (int offset : offsets) pdf.write(ascii(String.format(Locale.ROOT, "%010d 00000 n \n", offset)));
        pdf.write(ascii("trailer\n<< /Size " + (objects.size() + 1) + " /Root 1 0 R >>\nstartxref\n" + xref + "\n%%EOF"));
        java.nio.file.Files.write(absolute, pdf.toByteArray());
        return absolute;
    }

    private static String escape(String value) {
        return value.replace("\\", "\\\\").replace("(", "\\(").replace(")", "\\)");
    }
    private static byte[] ascii(String value) { return value.getBytes(java.nio.charset.StandardCharsets.US_ASCII); }
}

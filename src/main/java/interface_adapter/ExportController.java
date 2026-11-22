package interface_adapter;

import usecase.export.ExportInputBoundary;
import java.nio.file.Path;
import java.util.List;

public final class ExportController {
    private final ExportInputBoundary input;
    public ExportController(ExportInputBoundary input) { this.input = input; }
    public Path recipePdf(String id, Path path) { return input.recipePdf(id, path); }
    public Path nutritionPdf(String id, Path path) { return input.nutritionPdf(id, path); }
    public Path shoppingListPdf(String id, List<String> pantry, Path path) {
        return input.shoppingListPdf(id, pantry, path);
    }
    public Path mealPlanPdf(String id, Path path) { return input.mealPlanPdf(id, path); }
    public Path mealPlanIcs(String id, Path path) { return input.mealPlanIcs(id, path); }
}

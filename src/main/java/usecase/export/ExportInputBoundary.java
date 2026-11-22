package usecase.export;

import java.nio.file.Path;
import java.util.List;

public interface ExportInputBoundary {
    Path recipePdf(String recipeId, Path destination);
    Path nutritionPdf(String recipeId, Path destination);
    Path shoppingListPdf(String recipeId, List<String> pantryIngredients, Path destination);
    Path mealPlanPdf(String planId, Path destination);
    Path mealPlanIcs(String planId, Path destination);
}

package usecase.export;

import usecase.MealPlanRepository;
import usecase.RecipeCatalog;
import java.nio.file.Path;
import java.util.List;

/** UC4 implementation slot; all export buttons use this boundary. */
public final class ExportInteractor implements ExportInputBoundary {
    private final RecipeCatalog recipes;
    private final MealPlanRepository plans;
    public ExportInteractor(RecipeCatalog recipes, MealPlanRepository plans) {
        this.recipes = recipes;
        this.plans = plans;
    }
    @Override public Path recipePdf(String id, Path path) { throw pending(); }
    @Override public Path nutritionPdf(String id, Path path) { throw pending(); }
    @Override public Path shoppingListPdf(String id, List<String> pantry, Path path) { throw pending(); }
    @Override public Path mealPlanPdf(String id, Path path) { throw pending(); }
    @Override public Path mealPlanIcs(String id, Path path) { throw pending(); }
    private UnsupportedOperationException pending() {
        return new UnsupportedOperationException("UC4 export implementation pending");
    }
}

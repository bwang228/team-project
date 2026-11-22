package interface_adapter;

import entity.MealType;
import usecase.planner.PlannerInputBoundary;
import java.time.LocalDate;

public final class PlannerController {
    private final PlannerInputBoundary input;
    public PlannerController(PlannerInputBoundary input) { this.input = input; }
    public void addRecipe(String planId, String recipeId, LocalDate date, MealType type, int servings) {
        input.addRecipe(planId, recipeId, date, type, servings);
    }
}

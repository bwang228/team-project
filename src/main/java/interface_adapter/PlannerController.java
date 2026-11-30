package interface_adapter;

import entity.MealPlan;
import entity.MealType;
import usecase.planner.PlannerInputBoundary;

import java.time.LocalDate;
import java.util.Objects;

/** Passes meal planner requests from the view to the use case. */
public final class PlannerController {
    private final PlannerInputBoundary input;

    public PlannerController(PlannerInputBoundary input) {
        this.input = Objects.requireNonNull(input);
    }

    public MealPlan getPlan(String planId) {
        return input.getPlan(planId);
    }

    public void addRecipe(String planId, String recipeId, LocalDate date,
                          MealType type, int servings) {
        input.addRecipe(planId, recipeId, date, type, servings);
    }

    public void removeRecipe(String planId, LocalDate date, MealType type) {
        input.removeRecipe(planId, date, type);
    }
}

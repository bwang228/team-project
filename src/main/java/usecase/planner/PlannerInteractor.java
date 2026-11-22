package usecase.planner;

import entity.MealPlan;
import entity.MealType;
import usecase.MealPlanRepository;
import usecase.RecipeCatalog;
import java.time.LocalDate;

/** UC3 implementation slot. Depends on shared gateways, never on UC1/UC2 interactors. */
public final class PlannerInteractor implements PlannerInputBoundary {
    private final MealPlanRepository plans;
    private final RecipeCatalog recipes;
    public PlannerInteractor(MealPlanRepository plans, RecipeCatalog recipes) {
        this.plans = plans;
        this.recipes = recipes;
    }
    @Override public MealPlan getPlan(String planId) {
        throw new UnsupportedOperationException("UC3 get plan implementation pending");
    }
    @Override public void addRecipe(String planId, String recipeId, LocalDate date, MealType mealType, int servings) {
        throw new UnsupportedOperationException("UC3 add recipe implementation pending");
    }
    @Override public void removeRecipe(String planId, LocalDate date, MealType mealType) {
        throw new UnsupportedOperationException("UC3 remove recipe implementation pending");
    }
}

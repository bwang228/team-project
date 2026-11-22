package usecase.planner;

import entity.MealPlan;
import entity.MealType;
import java.time.LocalDate;

public interface PlannerInputBoundary {
    MealPlan getPlan(String planId);
    void addRecipe(String planId, String recipeId, LocalDate date, MealType mealType, int servings);
    void removeRecipe(String planId, LocalDate date, MealType mealType);
}

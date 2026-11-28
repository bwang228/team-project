package usecase.planner;

import entity.MealPlan;
import entity.MealType;
import entity.PlannedMeal;
import usecase.MealPlanRepository;
import usecase.RecipeCatalog;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** Manages weekly meal plans through the shared repository and recipe gateways. */
public final class PlannerInteractor implements PlannerInputBoundary {
    private final MealPlanRepository plans;
    private final RecipeCatalog recipes;

    public PlannerInteractor(MealPlanRepository plans, RecipeCatalog recipes) {
        this.plans = Objects.requireNonNull(plans);
        this.recipes = Objects.requireNonNull(recipes);
    }

    @Override
    public MealPlan getPlan(String planId) {
        if (planId == null || planId.isBlank()) {
            throw new IllegalArgumentException("Plan ID is required");
        }
        return plans.findById(planId).orElseGet(() -> emptyPlan(planId));
    }

    @Override
    public void addRecipe(String planId, String recipeId, LocalDate date,
                          MealType mealType, int servings) {
        MealPlan plan = getPlan(planId);
        validateSlot(plan, date, mealType);
        if (recipeId == null || recipeId.isBlank() || servings <= 0) {
            throw new IllegalArgumentException("Recipe ID and positive servings are required");
        }
        if (recipes.findById(recipeId).isEmpty()) {
            throw new IllegalArgumentException("Recipe not found: " + recipeId);
        }
        List<PlannedMeal> meals = new ArrayList<>(plan.getMeals());
        meals.removeIf(meal -> matchesSlot(meal, date, mealType));
        meals.add(new PlannedMeal(date, mealType, recipeId, servings));
        plans.save(new MealPlan(plan.getId(), plan.getWeekStart(), meals));
    }

    @Override
    public void removeRecipe(String planId, LocalDate date, MealType mealType) {
        MealPlan plan = getPlan(planId);
        validateSlot(plan, date, mealType);
        List<PlannedMeal> meals = new ArrayList<>(plan.getMeals());
        if (meals.removeIf(meal -> matchesSlot(meal, date, mealType))) {
            plans.save(new MealPlan(plan.getId(), plan.getWeekStart(), meals));
        }
    }

    /** New weekly plans use their Monday date (ISO yyyy-MM-dd) as the ID. */
    private MealPlan emptyPlan(String planId) {
        LocalDate weekStart;
        try {
            weekStart = LocalDate.parse(planId);
        } catch (DateTimeParseException exception) {
            throw new IllegalArgumentException("New plan ID must be a Monday date (yyyy-MM-dd)", exception);
        }
        if (weekStart.getDayOfWeek() != DayOfWeek.MONDAY) {
            throw new IllegalArgumentException("Week must start on Monday");
        }
        return new MealPlan(planId, weekStart, List.of());
    }

    private void validateSlot(MealPlan plan, LocalDate date, MealType mealType) {
        if (date == null || mealType == null || date.isBefore(plan.getWeekStart())
                || !date.isBefore(plan.getWeekStart().plusDays(7))) {
            throw new IllegalArgumentException("Select a date in the plan's week and a meal type");
        }
    }

    private boolean matchesSlot(PlannedMeal meal, LocalDate date, MealType mealType) {
        return meal.getDate().equals(date) && meal.getMealType() == mealType;
    }
}

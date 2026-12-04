package usecase.planner;

import entity.MealPlan;
import entity.MealType;
import entity.PlannedMeal;
import entity.Recipe;
import usecase.MealPlanRepository;
import usecase.RecipeCatalog;
import usecase.RecipeDataAccessException;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Manages weekly meal plans through the shared repository and recipe gateways. */
public final class PlannerInteractor implements PlannerInputBoundary {
    private final MealPlanRepository plans;
    private final RecipeCatalog recipes;
    // Failed/missing IDs are cached too, avoiding repeated requests while navigating weeks.
    private final Map<String, String> recipeTitles = new HashMap<>();
    private boolean titleLookupUnavailable;

    public PlannerInteractor(MealPlanRepository plans, RecipeCatalog recipes) {
        this.plans = Objects.requireNonNull(plans);
        this.recipes = Objects.requireNonNull(recipes);
    }

    @Override
    public synchronized MealPlan getPlan(String planId) {
        MealPlan plan = loadPlan(planId);
        for (PlannedMeal meal : plan.getMeals()) {
            if (!meal.getRecipeTitle().isBlank()) recipeTitles.put(meal.getRecipeId(), meal.getRecipeTitle());
        }
        List<PlannedMeal> meals = new ArrayList<>();
        boolean changed = false;
        for (PlannedMeal meal : plan.getMeals()) {
            String title = meal.getRecipeTitle().isBlank() ? resolveTitle(meal.getRecipeId()) : null;
            if (title != null && !title.isBlank()) {
                meals.add(new PlannedMeal(meal.getDate(), meal.getMealType(), meal.getRecipeId(),
                        title, meal.getServings()));
                changed = true;
            } else {
                meals.add(meal);
            }
        }
        if (!changed) return plan;
        MealPlan resolved = new MealPlan(plan.getId(), plan.getWeekStart(), meals);
        plans.save(resolved);
        return resolved;
    }

    private MealPlan loadPlan(String planId) {
        if (planId == null || planId.isBlank()) {
            throw new IllegalArgumentException("Plan ID is required");
        }
        return plans.findById(planId).orElseGet(() -> emptyPlan(planId));
    }

    @Override
    public synchronized void addRecipe(String planId, String recipeId, LocalDate date,
                          MealType mealType, int servings) {
        MealPlan plan = loadPlan(planId);
        validateSlot(plan, date, mealType);
        if (recipeId == null || recipeId.isBlank() || servings <= 0) {
            throw new IllegalArgumentException("Recipe ID and positive servings are required");
        }
        Recipe recipe = recipes.findById(recipeId)
                .orElseThrow(() -> new IllegalArgumentException("Recipe not found: " + recipeId));
        List<PlannedMeal> meals = new ArrayList<>(plan.getMeals());
        meals.removeIf(meal -> matchesSlot(meal, date, mealType));
        meals.add(new PlannedMeal(date, mealType, recipeId, recipe.getTitle(), servings));
        plans.save(new MealPlan(plan.getId(), plan.getWeekStart(), meals));
    }

    @Override
    public synchronized void removeRecipe(String planId, LocalDate date, MealType mealType) {
        MealPlan plan = loadPlan(planId);
        validateSlot(plan, date, mealType);
        List<PlannedMeal> meals = new ArrayList<>(plan.getMeals());
        if (meals.removeIf(meal -> matchesSlot(meal, date, mealType))) {
            plans.save(new MealPlan(plan.getId(), plan.getWeekStart(), meals));
        }
    }

    /** Best-effort migration only: API failures must not prevent reading saved plans. */
    private String resolveTitle(String recipeId) {
        if (recipeTitles.containsKey(recipeId)) return recipeTitles.get(recipeId);
        if (titleLookupUnavailable) return null;
        String title = null;
        try {
            title = recipes.findById(recipeId).map(Recipe::getTitle)
                    .map(String::trim).filter(value -> !value.isBlank()).orElse(null);
        } catch (RecipeDataAccessException exception) {
            // Stop background migration for this session when the provider is unavailable.
            titleLookupUnavailable = true;
        } catch (IllegalArgumentException exception) {
            // An old ID may be unsupported by the currently configured provider.
        }
        recipeTitles.put(recipeId, title);
        return title;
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

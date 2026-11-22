package entity;

import java.time.LocalDate;
import java.util.Objects;

public final class PlannedMeal {
    private final LocalDate date;
    private final MealType mealType;
    private final String recipeId;
    private final int servings;

    public PlannedMeal(LocalDate date, MealType mealType, String recipeId, int servings) {
        this.date = Objects.requireNonNull(date);
        this.mealType = Objects.requireNonNull(mealType);
        this.recipeId = Objects.requireNonNull(recipeId);
        this.servings = servings;
    }

    public LocalDate getDate() { return date; }
    public MealType getMealType() { return mealType; }
    public String getRecipeId() { return recipeId; }
    public int getServings() { return servings; }
}

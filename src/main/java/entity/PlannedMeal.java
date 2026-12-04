package entity;

import java.time.LocalDate;
import java.util.Objects;

public final class PlannedMeal {
    private final LocalDate date;
    private final MealType mealType;
    private final String recipeId;
    private final String recipeTitle;
    private final int servings;

    public PlannedMeal(LocalDate date, MealType mealType, String recipeId, int servings) {
        this(date, mealType, recipeId, "", servings);
    }

    public PlannedMeal(LocalDate date, MealType mealType, String recipeId, String recipeTitle, int servings) {
        this.date = Objects.requireNonNull(date);
        this.mealType = Objects.requireNonNull(mealType);
        this.recipeId = Objects.requireNonNull(recipeId);
        this.recipeTitle = recipeTitle == null ? "" : recipeTitle.trim();
        this.servings = servings;
    }

    public LocalDate getDate() { return date; }
    public MealType getMealType() { return mealType; }
    public String getRecipeId() { return recipeId; }
    /** Empty for legacy plans whose recipe title has not yet been resolved. */
    public String getRecipeTitle() { return recipeTitle; }
    public int getServings() { return servings; }
}

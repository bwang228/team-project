package entity;

import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

public final class MealPlan {
    private final String id;
    private final LocalDate weekStart;
    private final List<PlannedMeal> meals;

    public MealPlan(String id, LocalDate weekStart, List<PlannedMeal> meals) {
        this.id = Objects.requireNonNull(id);
        this.weekStart = Objects.requireNonNull(weekStart);
        this.meals = List.copyOf(meals);
    }

    public String getId() { return id; }
    public LocalDate getWeekStart() { return weekStart; }
    public List<PlannedMeal> getMeals() { return meals; }
}

package usecase;

import entity.MealPlan;
import java.util.Optional;

public interface MealPlanRepository {
    Optional<MealPlan> findById(String planId);
    void save(MealPlan plan);
}

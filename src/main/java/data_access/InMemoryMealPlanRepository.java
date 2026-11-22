package data_access;

import entity.MealPlan;
import usecase.MealPlanRepository;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/** Temporary storage contract; persisted implementation can replace it later. */
public final class InMemoryMealPlanRepository implements MealPlanRepository {
    private final Map<String, MealPlan> plans = new HashMap<>();
    @Override public Optional<MealPlan> findById(String id) { return Optional.ofNullable(plans.get(id)); }
    @Override public void save(MealPlan plan) { plans.put(plan.getId(), plan); }
}

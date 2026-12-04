package data_access;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import entity.MealPlan;
import entity.MealType;
import entity.PlannedMeal;
import usecase.MealPlanRepository;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/** Stores weekly meal plans in a local JSON file. */
public final class FileMealPlanRepository implements MealPlanRepository {
    private final Path file;
    private final Gson gson = new GsonBuilder().setPrettyPrinting().create();

    public FileMealPlanRepository() {
        this(Path.of(System.getProperty("user.home"), ".team-project", "meal-plans.json"));
    }

    public FileMealPlanRepository(Path file) {
        this.file = Objects.requireNonNull(file).toAbsolutePath();
    }

    @Override
    public synchronized Optional<MealPlan> findById(String planId) {
        return Optional.ofNullable(loadPlans().get(planId));
    }

    @Override
    public synchronized void save(MealPlan plan) {
        Objects.requireNonNull(plan);
        Map<String, MealPlan> plans = loadPlans();
        plans.put(plan.getId(), plan);
        writePlans(plans);
    }

    private Map<String, MealPlan> loadPlans() {
        Map<String, MealPlan> plans = new LinkedHashMap<>();
        if (Files.notExists(file)) {
            return plans;
        }
        try {
            JsonArray array = JsonParser.parseString(Files.readString(file)).getAsJsonArray();
            for (JsonElement element : array) {
                MealPlan plan = decodePlan(element.getAsJsonObject());
                plans.put(plan.getId(), plan);
            }
            return plans;
        } catch (IOException e) {
            throw new UncheckedIOException("Could not read meal plans: " + file, e);
        } catch (RuntimeException e) {
            throw new IllegalStateException("Invalid meal plan JSON: " + file, e);
        }
    }

    private void writePlans(Map<String, MealPlan> plans) {
        JsonArray array = new JsonArray();
        for (MealPlan plan : plans.values()) {
            array.add(encodePlan(plan));
        }
        try {
            Files.createDirectories(file.getParent());
            Path temporary = Files.createTempFile(file.getParent(), "meal-plans-", ".tmp");
            try {
                Files.writeString(temporary, gson.toJson(array));
                try {
                    Files.move(temporary, file, StandardCopyOption.ATOMIC_MOVE,
                            StandardCopyOption.REPLACE_EXISTING);
                } catch (java.nio.file.AtomicMoveNotSupportedException e) {
                    Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING);
                }
            } finally {
                Files.deleteIfExists(temporary);
            }
        } catch (IOException e) {
            throw new UncheckedIOException("Could not save meal plans: " + file, e);
        }
    }

    private JsonObject encodePlan(MealPlan plan) {
        JsonObject object = new JsonObject();
        object.addProperty("id", plan.getId());
        object.addProperty("weekStart", plan.getWeekStart().toString());
        JsonArray meals = new JsonArray();
        for (PlannedMeal meal : plan.getMeals()) {
            JsonObject entry = new JsonObject();
            entry.addProperty("date", meal.getDate().toString());
            entry.addProperty("mealType", meal.getMealType().name());
            entry.addProperty("recipeId", meal.getRecipeId());
            entry.addProperty("recipeTitle", meal.getRecipeTitle());
            entry.addProperty("servings", meal.getServings());
            meals.add(entry);
        }
        object.add("meals", meals);
        return object;
    }

    private MealPlan decodePlan(JsonObject object) {
        List<PlannedMeal> meals = new ArrayList<>();
        for (JsonElement element : object.getAsJsonArray("meals")) {
            JsonObject entry = element.getAsJsonObject();
            meals.add(new PlannedMeal(
                    LocalDate.parse(entry.get("date").getAsString()),
                    MealType.valueOf(entry.get("mealType").getAsString()),
                    entry.get("recipeId").getAsString(),
                    entry.has("recipeTitle") && !entry.get("recipeTitle").isJsonNull()
                            ? entry.get("recipeTitle").getAsString() : "",
                    entry.get("servings").getAsInt()));
        }
        return new MealPlan(object.get("id").getAsString(),
                LocalDate.parse(object.get("weekStart").getAsString()), meals);
    }
}

package entity;

import java.util.List;
import java.util.Objects;
import java.util.Set;

/** Shared recipe model for all four use cases. IDs are provider-qualified, e.g. spoonacular:123. */
public final class Recipe {
    private final String id;
    private final String title;
    private final List<Ingredient> ingredients;
    private final List<String> instructions;
    private final NutritionInfo nutrition;
    private final Set<String> dietaryTags;
    private final int servings;
    private final String sourceName;
    private final String sourceUrl;

    public Recipe(String id, String title, List<Ingredient> ingredients, List<String> instructions,
                  NutritionInfo nutrition, Set<String> dietaryTags, int servings) {
        this(id, title, ingredients, instructions, nutrition, dietaryTags, servings, "", "");
    }

    public Recipe(String id, String title, List<Ingredient> ingredients, List<String> instructions,
                  NutritionInfo nutrition, Set<String> dietaryTags, int servings, String sourceName, String sourceUrl) {
        this.id = Objects.requireNonNull(id);
        this.title = Objects.requireNonNull(title);
        this.ingredients = List.copyOf(ingredients);
        this.instructions = List.copyOf(instructions);
        this.nutrition = nutrition;
        this.dietaryTags = Set.copyOf(dietaryTags);
        this.servings = servings;
        this.sourceName = Objects.requireNonNull(sourceName);
        this.sourceUrl = Objects.requireNonNull(sourceUrl);
    }

    public String getId() { return id; }
    public String getTitle() { return title; }
    public List<Ingredient> getIngredients() { return ingredients; }
    public List<String> getInstructions() { return instructions; }
    public NutritionInfo getNutrition() { return nutrition; }
    public Set<String> getDietaryTags() { return dietaryTags; }
    public int getServings() { return servings; }
    public String getSourceName() { return sourceName; }
    public String getSourceUrl() { return sourceUrl; }

    @Override public String toString() { return title; }
}

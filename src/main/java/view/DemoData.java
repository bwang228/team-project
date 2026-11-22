package view;

import entity.Ingredient;
import entity.NutritionInfo;
import entity.Recipe;
import java.util.List;
import java.util.Set;

/** UI preview only; replace with RecipeCatalog results when UC1/UC2 are implemented. */
final class DemoData {
    static final List<Recipe> RECIPES = List.of(
        new Recipe("demo:1", "Tomato Pasta", List.of(
            new Ingredient("pasta", 200, "g"), new Ingredient("tomato", 2, "pcs"),
            new Ingredient("olive oil", 1, "tbsp")),
            List.of("Boil pasta until tender.", "Cook tomato with olive oil.", "Combine and serve."),
            new NutritionInfo(420, 14, 65, 11), Set.of("Vegetarian"), 2),
        new Recipe("demo:2", "Chicken Rice Bowl", List.of(
            new Ingredient("chicken", 200, "g"), new Ingredient("rice", 1, "cup"),
            new Ingredient("carrot", 1, "pc")),
            List.of("Cook the rice.", "Cook chicken thoroughly.", "Add vegetables and serve."),
            new NutritionInfo(530, 38, 56, 13), Set.of("High protein"), 2),
        new Recipe("demo:3", "Chickpea Salad", List.of(
            new Ingredient("chickpeas", 1, "can"), new Ingredient("cucumber", 1, "pc"),
            new Ingredient("lemon", 1, "pc")),
            List.of("Drain chickpeas.", "Chop cucumber.", "Mix and season with lemon."),
            new NutritionInfo(310, 12, 42, 8), Set.of("Vegetarian", "Vegan"), 2)
    );
    private DemoData() { }
}

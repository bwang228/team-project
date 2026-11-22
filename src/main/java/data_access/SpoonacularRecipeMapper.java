package data_access;

import entity.*;
import com.google.gson.*;
import java.util.*;
import javax.swing.text.html.HTMLEditorKit;
import javax.swing.text.html.parser.ParserDelegator;
import java.io.StringReader;
import java.io.IOException;

/** API JSON stays in data_access. A missing macro makes nutrition unknown, never fabricated zero. */
final class SpoonacularRecipeMapper {
    Recipe map(JsonObject json) {
        String id = text(json, "id");
        String title = text(json, "title");
        if (!id.matches("[1-9][0-9]*") || title.isBlank()) throw new IllegalArgumentException("Invalid recipe");
        List<Ingredient> ingredients = new ArrayList<>();
        for (JsonElement value : array(json, "extendedIngredients")) {
            JsonObject item = value.getAsJsonObject();
            String name = text(item, "name");
            if (name.isBlank()) throw new IllegalArgumentException("Missing ingredient name");
            // Quantity uses the same basis as the recipe (not per serving).
            double amount = item.has("amount") && !item.get("amount").isJsonNull() ? item.get("amount").getAsDouble() : Double.NaN;
            ingredients.add(new Ingredient(name, amount, text(item, "unit")));
        }
        List<String> instructions = new ArrayList<>();
        for (JsonElement section : array(json, "analyzedInstructions")) {
            for (JsonElement value : array(section.getAsJsonObject(), "steps")) {
                String step = plainText(text(value.getAsJsonObject(), "step"));
                if (!step.isBlank()) instructions.add(step);
            }
        }
        if (instructions.isEmpty()) {
            String fallback = plainText(text(json, "instructions"));
            if (!fallback.isBlank()) instructions.add(fallback);
        }
        Set<String> tags = new LinkedHashSet<>();
        for (JsonElement diet : array(json, "diets")) tags.add(diet.getAsString());
        if (json.has("vegetarian") && json.get("vegetarian").getAsBoolean()) tags.add("Vegetarian");
        if (json.has("vegan") && json.get("vegan").getAsBoolean()) tags.add("Vegan");
        if (json.has("glutenFree") && json.get("glutenFree").getAsBoolean()) tags.add("Gluten-free");
        if (json.has("dairyFree") && json.get("dairyFree").getAsBoolean()) tags.add("Dairy-free");
        int servings = json.has("servings") && !json.get("servings").isJsonNull() ? json.get("servings").getAsInt() : 0;
        return new Recipe("spoonacular:" + id, title, ingredients, instructions, nutrition(json), tags, servings,
            text(json, "sourceName"), text(json, "sourceUrl"));
    }

    private NutritionInfo nutrition(JsonObject recipe) {
        if (!recipe.has("nutrition") || !recipe.get("nutrition").isJsonObject()) return null;
        Map<String, Double> values = new HashMap<>();
        for (JsonElement value : array(recipe.getAsJsonObject("nutrition"), "nutrients")) {
            JsonObject n = value.getAsJsonObject();
            String name = text(n, "name");
            String unit = text(n, "unit");
            if (!n.has("amount") || n.get("amount").isJsonNull()) continue;
            if ((name.equals("Calories") && unit.equalsIgnoreCase("kcal"))
                    || (Set.of("Protein", "Carbohydrates", "Fat").contains(name) && unit.equalsIgnoreCase("g"))) {
                double amount = n.get("amount").getAsDouble();
                if (Double.isFinite(amount) && amount >= 0) values.put(name, amount);
            }
        }
        if (!values.keySet().containsAll(Set.of("Calories", "Protein", "Carbohydrates", "Fat"))) return null;
        return new NutritionInfo(values.get("Calories"), values.get("Protein"), values.get("Carbohydrates"), values.get("Fat"));
    }

    static JsonArray array(JsonObject object, String name) {
        return !object.has(name) || object.get(name).isJsonNull() ? new JsonArray() : object.getAsJsonArray(name);
    }
    private static String text(JsonObject object, String name) {
        return !object.has(name) || object.get(name).isJsonNull() ? "" : object.get(name).getAsString();
    }
    private static String plainText(String html) {
        StringBuilder result = new StringBuilder();
        try {
            new ParserDelegator().parse(new StringReader(html), new HTMLEditorKit.ParserCallback() {
                @Override public void handleText(char[] data, int position) { result.append(data).append(' '); }
            }, true);
        } catch (IOException e) { throw new IllegalArgumentException("Invalid instructions"); }
        return result.toString().trim();
    }
}

import data_access.SpoonacularRecipeCatalog;
import entity.Recipe;
import usecase.*;
import java.util.*;

/** Opt-in live example, separate from the sample-data UI. Each run spends API quota. */
public final class ApiExample {
    private ApiExample() { }
    public static void main(String[] args) {
        try {
            RecipeCatalog recipes = SpoonacularRecipeCatalog.fromEnvironment();
            List<String> pantry = args.length == 0 ? List.of("tomato", "rice") : Arrays.asList(args);
            List<Recipe> results = recipes.searchByIngredients(pantry);
            System.out.println("Found " + results.size() + " recipes:");
            for (Recipe recipe : results) {
                System.out.println(recipe.getId() + " — " + recipe.getTitle());
                System.out.println("Instructions: " + recipe.getInstructions().size() + " steps");
                System.out.println("Source: " + recipe.getSourceName() + " " + recipe.getSourceUrl());
            }
        } catch (IllegalArgumentException | RecipeDataAccessException e) {
            System.err.println(e.getMessage());
            throw new IllegalStateException("API example could not complete; see the message above.");
        }
    }
}

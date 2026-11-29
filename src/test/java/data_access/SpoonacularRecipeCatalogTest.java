package data_access;

import entity.Recipe;
import usecase.*;
import usecase.RecipeDataAccessException.Reason;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import java.io.IOException;
import java.net.http.HttpRequest;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class SpoonacularRecipeCatalogTest {
    private static final String RECIPE = "{\"id\":123,\"title\":\"Pasta\",\"servings\":2,"
        + "\"extendedIngredients\":[{\"name\":\"tomato\",\"amount\":2,\"unit\":\"pcs\"}],"
        + "\"analyzedInstructions\":[{\"steps\":[{\"number\":1,\"step\":\"Cook pasta.\"}]}],"
        + "\"vegetarian\":true,\"sourceName\":\"Example Kitchen\",\"sourceUrl\":\"https://example.com/pasta\","
        + "\"nutrition\":{\"nutrients\":[{\"name\":\"Calories\",\"amount\":400,\"unit\":\"kcal\"},"
        + "{\"name\":\"Protein\",\"amount\":20,\"unit\":\"g\"},"
        + "{\"name\":\"Carbohydrates\",\"amount\":50,\"unit\":\"g\"},"
        + "{\"name\":\"Fat\",\"amount\":10,\"unit\":\"g\"}]}}";

    @Test void mapsDetailAndKeepsKeyOutOfUrl() {
        List<HttpRequest> calls = new ArrayList<>();
        SpoonacularRecipeCatalog catalog = new SpoonacularRecipeCatalog("test-secret", 5, request -> {
            calls.add(request); return new SpoonacularRecipeCatalog.Response(200, RECIPE);
        });
        Recipe recipe = catalog.findById("spoonacular:123").orElseThrow();
        assertEquals("spoonacular:123", recipe.getId());
        assertEquals(2, recipe.getServings());
        assertEquals("tomato", recipe.getIngredients().get(0).getName());
        assertEquals(List.of("Cook pasta."), recipe.getInstructions());
        assertEquals(400, recipe.getNutrition().getCalories()); // already per serving; no division
        assertTrue(recipe.getDietaryTags().contains("Vegetarian"));
        assertEquals("https://example.com/pasta", recipe.getSourceUrl());
        assertEquals("test-secret", calls.get(0).headers().firstValue("x-api-key").orElseThrow());
        assertFalse(calls.get(0).uri().toString().contains("test-secret"));
        assertTrue(calls.get(0).uri().getQuery().contains("includeNutrition=true"));
    }

    @Test void ingredientSearchLoadsFullDetailsInBulkPreservingRank() {
        List<HttpRequest> calls = new ArrayList<>();
        SpoonacularRecipeCatalog catalog = new SpoonacularRecipeCatalog("test", 5, request -> {
            calls.add(request);
            if (calls.size() == 1) return new SpoonacularRecipeCatalog.Response(200, "[{\"id\":456},{\"id\":123}]");
            return new SpoonacularRecipeCatalog.Response(200, "[" + RECIPE + "," + RECIPE.replace("123", "456") + "]");
        });
        List<Recipe> recipes = catalog.searchByIngredients(List.of(" TOMATO ", "rice", "tomato"));
        assertEquals(List.of("spoonacular:456", "spoonacular:123"), List.of(recipes.get(0).getId(), recipes.get(1).getId()));
        assertTrue(calls.get(0).uri().getQuery().contains("ingredients=rice,tomato"));
        assertEquals("/recipes/informationBulk", calls.get(1).uri().getPath());
        assertEquals(400, recipes.get(0).getNutrition().getCalories());
    }

    @Test void emptySearchUsesOnlyOneCall() {
        int[] count = {0};
        SpoonacularRecipeCatalog catalog = new SpoonacularRecipeCatalog("test", 5, r -> {
            count[0]++; return new SpoonacularRecipeCatalog.Response(200, "[]");
        });
        assertTrue(catalog.searchByIngredients(List.of("rice")).isEmpty());
        assertEquals(1, count[0]);
    }

    @Test void translatesDietIntolerancesAndNutritionFilters() {
        SpoonacularRecipeCatalog catalog = new SpoonacularRecipeCatalog("test", 5, request -> {
            String query = java.net.URLDecoder.decode(request.uri().getRawQuery(), java.nio.charset.StandardCharsets.UTF_8);
            assertTrue(query.contains("diet=vegetarian"));
            assertTrue(query.contains("intolerances=dairy,peanut,tree nut"));
            assertTrue(query.contains("maxCalories=600.0"));
            assertTrue(query.contains("minProtein=30.0"));
            assertTrue(query.contains("addRecipeInstructions=true"));
            return new SpoonacularRecipeCatalog.Response(200, "{\"results\":[" + RECIPE + "]}");
        });
        assertEquals(1, catalog.searchFiltered(new RecipeQuery(List.of("tomato"),
            Set.of("Vegetarian", "Dairy-free", "Nut-free", "High protein"), 600.0, 30.0)).size());
    }

    @Test void highProteinUsesDocumentedDefault() {
        SpoonacularRecipeCatalog catalog = new SpoonacularRecipeCatalog("test", 5, r -> {
            assertTrue(r.uri().getQuery().contains("minProtein=25.0"));
            return new SpoonacularRecipeCatalog.Response(200, "{\"results\":[]}");
        });
        assertTrue(catalog.searchFiltered(new RecipeQuery(List.of(), Set.of("High protein"), null, null)).isEmpty());
    }

    @Test void missingOptionalFieldsRemainUnknownAndHtmlIsPlainText() {
        SpoonacularRecipeCatalog catalog = responding(200, "{\"id\":123,\"title\":\"Soup\","
            + "\"instructions\":\"<p>Heat &amp; stir.</p><script>bad()</script>\","
            + "\"nutrition\":{\"nutrients\":[{\"name\":\"Calories\",\"amount\":40,\"unit\":\"kcal\"}]}}");
        Recipe recipe = catalog.findById("spoonacular:123").orElseThrow();
        assertNull(recipe.getNutrition());
        assertEquals(0, recipe.getServings());
        assertEquals(List.of("Heat & stir."), recipe.getInstructions());
        assertTrue(recipe.getIngredients().isEmpty());
    }

    @ParameterizedTest @CsvSource({"401,AUTHENTICATION", "403,AUTHENTICATION", "402,QUOTA_EXCEEDED", "429,RATE_LIMITED", "500,PROVIDER_ERROR"})
    void classifiesErrorsWithoutLeakingResponseBody(int status, Reason reason) {
        RecipeDataAccessException e = assertThrows(RecipeDataAccessException.class,
            () -> responding(status, "private-api-key").findById("spoonacular:123"));
        assertEquals(reason, e.getReason()); assertEquals(status, e.getStatusCode());
        assertFalse(e.toString().contains("private-api-key")); assertNull(e.getCause());
    }

    @Test void detail404MeansNotFound() { assertTrue(responding(404, "{}").findById("spoonacular:123").isEmpty()); }

    @ParameterizedTest @org.junit.jupiter.params.provider.ValueSource(strings = {"not json", "{}", "null", "{\"id\":123}"})
    void rejectsInvalidResponses(String body) {
        assertEquals(Reason.INVALID_RESPONSE, assertThrows(RecipeDataAccessException.class,
            () -> responding(200, body).findById("spoonacular:123")).getReason());
    }

    @Test void rejectsInvalidInputsBeforeRequest() {
        SpoonacularRecipeCatalog catalog = new SpoonacularRecipeCatalog("test", 5, r -> { fail("Must not call API"); return null; });
        assertThrows(IllegalArgumentException.class, () -> new SpoonacularRecipeCatalog(" "));
        assertThrows(IllegalArgumentException.class, () -> catalog.findById("demo:1"));
        assertThrows(IllegalArgumentException.class, () -> catalog.searchByIngredients(List.of(" ")));
        assertThrows(IllegalArgumentException.class, () -> catalog.searchFiltered(new RecipeQuery(List.of(), Set.of("unknown"), null, null)));
        assertThrows(IllegalArgumentException.class, () -> catalog.searchFiltered(new RecipeQuery(List.of(), Set.of(), Double.NaN, null)));
    }

    @Test void networkFailuresAreSanitized() {
        SpoonacularRecipeCatalog catalog = new SpoonacularRecipeCatalog("test", 5, r -> { throw new IOException("secret"); });
        RecipeDataAccessException e = assertThrows(RecipeDataAccessException.class, () -> catalog.findById("spoonacular:123"));
        assertEquals(Reason.NETWORK, e.getReason()); assertNull(e.getCause()); assertFalse(e.toString().contains("secret"));
    }

    @Test void interruptionIsPreserved() {
        try {
            SpoonacularRecipeCatalog catalog = new SpoonacularRecipeCatalog("test", 5, r -> { throw new InterruptedException(); });
            assertThrows(RecipeDataAccessException.class, () -> catalog.findById("spoonacular:123"));
            assertTrue(Thread.currentThread().isInterrupted());
        } finally { Thread.interrupted(); }
    }

    @Test void combinedSearchSendsRequiredIngredientsAndAllFilterParameters() {
        SpoonacularRecipeCatalog catalog = new SpoonacularRecipeCatalog("test", 5, request -> {
            String query = java.net.URLDecoder.decode(request.uri().getRawQuery(), java.nio.charset.StandardCharsets.UTF_8);
            assertTrue(query.contains("includeIngredients=chicken,rice"));
            assertTrue(query.contains("intolerances=dairy"));
            assertTrue(query.contains("maxCalories=600.0"));
            assertTrue(query.contains("minProtein=20.0"));
            return new SpoonacularRecipeCatalog.Response(200, "{\"results\":[]}");
        });
        assertTrue(catalog.searchFiltered(new RecipeQuery(List.of(" RICE ", "chicken"),
            Set.of("Dairy-free"), 600.0, 20.0)).isEmpty());
    }

    private static SpoonacularRecipeCatalog responding(int status, String body) {
        return new SpoonacularRecipeCatalog("test", 5, request -> new SpoonacularRecipeCatalog.Response(status, body));
    }
}

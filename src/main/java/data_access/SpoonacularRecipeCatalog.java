package data_access;

import entity.Recipe;
import usecase.*;
import usecase.RecipeDataAccessException.Reason;
import com.google.gson.*;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;
import java.util.stream.Collectors;

/** Shared synchronous gateway. Use outside Swing's EDT, and share one instance across use cases.
 * No automatic retries or response cache: calls spend quota and provider caching requires permission.
 */
public final class SpoonacularRecipeCatalog implements RecipeCatalog {
    private static final String BASE = "https://api.spoonacular.com";
    private final String apiKey;
    private final int resultLimit;
    private final Transport transport;
    private final SpoonacularRecipeMapper mapper = new SpoonacularRecipeMapper();
    private long lastRequestNanos;

    public SpoonacularRecipeCatalog(String apiKey) { this(apiKey, 5); }

    /** Small default result count limits quota costs. */
    public SpoonacularRecipeCatalog(String apiKey, int resultLimit) {
        this(apiKey, resultLimit, defaultTransport());
    }

    // Dependency injection for offline tests; no network calls are needed in unit tests.
    SpoonacularRecipeCatalog(String apiKey, int resultLimit, Transport transport) {
        if (apiKey == null || apiKey.isBlank()) {
            throw new IllegalArgumentException("Set SPOONACULAR_API_KEY in your run configuration.");
        }
        if (resultLimit < 1 || resultLimit > 100) throw new IllegalArgumentException("Result limit must be 1–100.");
        this.apiKey = apiKey.trim();
        this.resultLimit = resultLimit;
        this.transport = Objects.requireNonNull(transport);
    }

    public static SpoonacularRecipeCatalog fromEnvironment() {
        return new SpoonacularRecipeCatalog(System.getenv("SPOONACULAR_API_KEY"));
    }

    /** Ingredient search is one ranking call plus one bulk detail call; preserves API ranking. */
    @Override public synchronized List<Recipe> searchByIngredients(List<String> ingredients) {
        List<String> names = cleanIngredients(ingredients);

        if (names.isEmpty()) throw new IllegalArgumentException("Enter at least one ingredient.");
        JsonElement json = request("/recipes/findByIngredients", params(
            "ingredients", String.join(",", names), "number", resultLimit,
            "ranking", 2, "ignorePantry", false), false);

        try {
            List<String> ids = new ArrayList<>();

            for (JsonElement item : json.getAsJsonArray()) {
                String id = item.getAsJsonObject().get("id").getAsString();
                if (!id.matches("[1-9][0-9]*")) throw new IllegalArgumentException();
                if (!ids.contains(id)) ids.add(id);
            }

            if (ids.isEmpty()) return List.of();
            JsonArray details = request("/recipes/informationBulk", params("ids", String.join(",", ids),
                "includeNutrition", true), false).getAsJsonArray();
            Map<String, Recipe> mapped = new HashMap<>();

            for (JsonElement detail : details) {
                Recipe recipe = mapper.map(detail.getAsJsonObject());
                mapped.put(recipe.getId(), recipe);
            }

            List<Recipe> ordered = new ArrayList<>();
            for (String id : ids) {
                Recipe recipe = mapped.get("spoonacular:" + id);

                if (recipe == null) throw new IllegalArgumentException();
                ordered.add(recipe);
            }
            return List.copyOf(ordered);
        } catch (RuntimeException e) { throw responseFailure(e); }
    }

    /** Supports Vegetarian, Vegan, Gluten-free, Dairy-free, Nut-free, High protein and Any diet.
     * High protein defaults to >=25 g per serving unless an explicit minimum is supplied.
     */
    @Override public synchronized List<Recipe> searchFiltered(RecipeQuery query) {
        Objects.requireNonNull(query, "query");
        Map<String, String> parameters = params("number", resultLimit, "addRecipeInformation", true,
            "addRecipeInstructions", true, "addRecipeNutrition", true, "fillIngredients", true);
        List<String> names = cleanIngredients(query.getIngredients());
        if (!names.isEmpty()) parameters.put("includeIngredients", String.join(",", names));
        Set<String> diets = new TreeSet<>();
        Set<String> intolerances = new TreeSet<>();
        boolean highProtein = false;
        for (String tag : query.getDietaryTags()) {
            switch (tag.trim().toLowerCase(Locale.ROOT).replace('-', ' ')) {
                case "any diet": break;
                case "vegetarian": diets.add("vegetarian"); break;
                case "vegan": diets.add("vegan"); break;
                case "gluten free": intolerances.add("gluten"); break;
                case "dairy free": intolerances.add("dairy"); break;
                case "nut free": intolerances.add("peanut"); intolerances.add("tree nut"); break;
                case "high protein": highProtein = true; break;
                default: throw new IllegalArgumentException("Unsupported dietary tag: " + tag);
            }
        }
        if (!diets.isEmpty()) parameters.put("diet", String.join(",", diets));
        if (!intolerances.isEmpty()) parameters.put("intolerances", String.join(",", intolerances));
        addNumber(parameters, "maxCalories", query.getMaxCaloriesPerServing());
        addNumber(parameters, "minProtein", query.getMinProteinGramsPerServing() != null
            ? query.getMinProteinGramsPerServing() : highProtein ? 25.0 : null);
        JsonElement response = request("/recipes/complexSearch", parameters, false);
        try {
            JsonObject object = response.getAsJsonObject();
            if (!object.has("results") || !object.get("results").isJsonArray()) throw new IllegalArgumentException();
            List<Recipe> recipes = new ArrayList<>();
            for (JsonElement item : object.getAsJsonArray("results")) recipes.add(mapper.map(item.getAsJsonObject()));
            return List.copyOf(recipes);
        } catch (RuntimeException e) { throw responseFailure(e); }
    }

    /** Only provider-qualified IDs are accepted; a provider 404 becomes Optional.empty(). */
    @Override public synchronized Optional<Recipe> findById(String recipeId) {
        if (recipeId == null || !recipeId.matches("spoonacular:[1-9][0-9]*")) {
            throw new IllegalArgumentException("Expected a recipe ID such as spoonacular:716429.");
        }
        JsonElement json = request("/recipes/" + recipeId.substring("spoonacular:".length()) + "/information",
            params("includeNutrition", true), true);
        if (json == null) return Optional.empty();
        try {
            Recipe recipe = mapper.map(json.getAsJsonObject());
            if (!recipe.getId().equals(recipeId)) throw new IllegalArgumentException();
            return Optional.of(recipe);
        } catch (RuntimeException e) { throw responseFailure(e); }
    }

    private JsonElement request(String path, Map<String, String> parameters, boolean allowNotFound) {
        String query = parameters.entrySet().stream()
            .map(e -> encode(e.getKey()) + "=" + encode(e.getValue())).collect(Collectors.joining("&"));
        HttpRequest request = HttpRequest.newBuilder(URI.create(BASE + path + "?" + query))
            .timeout(Duration.ofSeconds(20)).header("x-api-key", apiKey).header("Accept", "application/json").GET().build();
        final Response response;
        try {
            // A shared instance serializes requests and spaces them by >=1.1 seconds.
            long remaining = 1_100_000_000L - (System.nanoTime() - lastRequestNanos);
            if (lastRequestNanos != 0 && remaining > 0) Thread.sleep((remaining + 999_999L) / 1_000_000L);
            lastRequestNanos = System.nanoTime();
            response = transport.send(request);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RecipeDataAccessException(Reason.NETWORK, 0, "Recipe request interrupted.");
        } catch (IOException e) {
            // Do not expose request URI, headers, response body, or underlying exception (may include credentials).
            throw new RecipeDataAccessException(Reason.NETWORK, 0, "Cannot reach Spoonacular. Check your connection and try again.");
        }
        if (response.status == 404 && allowNotFound) return null;
        if (response.status < 200 || response.status >= 300) {
            Reason reason;
            String message;
            switch (response.status) {
                case 401: case 403: reason = Reason.AUTHENTICATION; message = "Spoonacular rejected your API key or access."; break;
                case 402: reason = Reason.QUOTA_EXCEEDED; message = "Spoonacular quota exhausted. Check your console."; break;
                case 429: reason = Reason.RATE_LIMITED; message = "Spoonacular rate limit reached. Wait before trying again."; break;
                default: reason = Reason.PROVIDER_ERROR; message = "Spoonacular request failed (HTTP " + response.status + ").";
            }
            throw new RecipeDataAccessException(reason, response.status, message);
        }
        try {
            JsonElement parsed = JsonParser.parseString(response.body);
            if (parsed.isJsonNull()) throw new IllegalArgumentException();
            return parsed;
        } catch (RuntimeException e) { throw responseFailure(e); }
    }

    private static RecipeDataAccessException responseFailure(RuntimeException e) {
        if (e instanceof RecipeDataAccessException) return (RecipeDataAccessException) e;
        return new RecipeDataAccessException(Reason.INVALID_RESPONSE, 200, "Spoonacular returned incomplete or invalid recipe data.");
    }
    private static String encode(String value) { return URLEncoder.encode(value, StandardCharsets.UTF_8); }
    private static List<String> cleanIngredients(List<String> ingredients) {
        Objects.requireNonNull(ingredients, "ingredients");
        return ingredients.stream().map(name -> Objects.requireNonNull(name, "ingredient").trim().toLowerCase(Locale.ROOT))
            .filter(name -> !name.isEmpty()).distinct().sorted().collect(Collectors.toList());
    }
    private static void addNumber(Map<String, String> parameters, String key, Double value) {
        if (value != null) {
            if (!Double.isFinite(value) || value < 0) throw new IllegalArgumentException(key + " must be a finite non-negative number.");
            parameters.put(key, value.toString());
        }
    }
    private static Map<String, String> params(Object... pairs) {
        Map<String, String> result = new LinkedHashMap<>();
        for (int i = 0; i < pairs.length; i += 2) result.put(pairs[i].toString(), pairs[i + 1].toString());
        return result;
    }
    private static Transport defaultTransport() {
        HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10))
            .followRedirects(HttpClient.Redirect.NEVER).build();
        return request -> {
            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            return new Response(response.statusCode(), response.body());
        };
    }
    @FunctionalInterface interface Transport { Response send(HttpRequest request) throws IOException, InterruptedException; }
    static final class Response {
        final int status;
        final String body;
        Response(int status, String body) { this.status = status; this.body = body; }
    }
}

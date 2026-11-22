# Shared Spoonacular gateway

The API adapter is implemented; each use case can call the existing `RecipeCatalog` interface. The Swing app still starts in sample-data preview mode. Its controllers and interactors are not automatically implemented by this change.

## Personal key configuration

Register directly with Spoonacular, then obtain your key from https://spoonacular.com/food-api/console.

In IntelliJ, open your application's run configuration and set the environment variable `SPOONACULAR_API_KEY` to your own key. Alternatively, set it in the terminal from which you start Maven/Java. `.env.example` documents the variable name; Java does not automatically load `.env`. Never put the real key into source files or commit it.

## Create ONE shared gateway at application startup

```java
RecipeCatalog recipes = SpoonacularRecipeCatalog.fromEnvironment();
MealPlanRepository plans = new InMemoryMealPlanRepository();

SearchInteractor uc1 = new SearchInteractor(recipes);
FilterInteractor uc2 = new FilterInteractor(recipes);
PlannerInteractor uc3 = new PlannerInteractor(plans, recipes);
ExportInteractor uc4 = new ExportInteractor(recipes, plans);
```

All four interactors already accept these constructor arguments. Their business methods are still placeholders. Put the startup composition in `AppFrame` or a future app builder, then connect each Controller to its corresponding interactor and View. Do not instantiate an adapter for every button click.

## Calls inside each use case

UC1 ingredient search:

```java
List<Recipe> matches = recipes.searchByIngredients(List.of("chicken", "rice"));
```

This makes one `findByIngredients` call plus one `informationBulk` call for full ingredients, instructions, and per-serving nutrition. No bulk call is made for empty results. The result limit defaults to five. The pantry list must contain at least one nonblank ingredient. Ingredient matching for a shopping list remains UC1 business logic, not an API-adapter responsibility.

UC2 combined ingredient, diet, and nutrition search:

```java
RecipeQuery query = new RecipeQuery(
    List.of("tomato"), Set.of("Vegetarian", "Dairy-free"),
    600.0, 20.0 // maximum kcal and minimum protein grams, per serving
);
List<Recipe> matches = recipes.searchFiltered(query);
```

Supported tags (case insensitive, hyphens or spaces): `Vegetarian`, `Vegan`, `Gluten-free`, `Dairy-free`, `Nut-free`, `High protein`, `Any diet`. Unsupported tags are rejected before any HTTP call. `Nut-free` maps to both peanut and tree-nut intolerances. `High protein` sets a minimum of 25 g per serving when no explicit minimum is supplied; this is our app's configurable convention, not a provider diet label. Null numeric bounds mean no constraint. Zero is a valid bound; negative, NaN, and infinite bounds are rejected. An empty ingredient list allows diet-only search. Filter matching depends on provider data; dietary tags are not allergy guarantees.

UC3 and UC4 look up the same recipe ID returned from search:

```java
Optional<Recipe> found = recipes.findById("spoonacular:716429");
if (found.isEmpty()) {
    // Tell the user this recipe is no longer available.
} else {
    Recipe recipe = found.get();
    // UC3: display it and save its ID in a PlannedMeal.
    // UC4: use its ingredients/instructions/nutrition to build a document.
}
```

`demo:1` is not a real Spoonacular ID and will be rejected. `Optional.empty()` means HTTP 404 only. Authentication or network failure is NOT an empty result.

All methods return the existing immutable `Recipe` entity. `nutrition == null` means unavailable or incomplete macro data, and instructions may be empty. Nutrition amounts are per serving and are not divided again. Ingredient quantities are for the whole recipe; an unknown quantity is `Double.NaN`, and an unknown serving count is zero. Scale only when the quantity and serving count are known. `sourceName` and `sourceUrl` were added with getters and a compatible constructor overload so the UI and UC4 can retain original recipe attribution.

## Errors and Swing

Invalid local input throws `IllegalArgumentException`. API failures throw `RecipeDataAccessException`, with a `Reason` enum and HTTP status:

- 401/403: `AUTHENTICATION`
- 402: `QUOTA_EXCEEDED`
- 429: `RATE_LIMITED`
- Other failed status: `PROVIDER_ERROR`
- Timeout, connection failure or interruption: `NETWORK`
- Invalid JSON/data: `INVALID_RESPONSE`

Translate these into your presenter/UI message. Error messages intentionally exclude the API key, response body, and low-level exception. There are no automatic retries that could spend quota unexpectedly. The shared adapter serializes requests and spaces starts by at least 1.1 seconds; separate processes/machines still have their own limits. Network calls use 10-second connect and 20-second request timeouts.

The gateway is synchronous. In Swing, invoke the Controller from a `SwingWorker.doInBackground()` and update the UI from `done()`. Do not call the network on the Event Dispatch Thread.

## Try it

Offline checks (no key and no network calls to Spoonacular):

```sh
mvn test
```

An opt-in live example (uses your configured key and spends quota):

```sh
mvn -q compile exec:java -Dexec.mainClass=ApiExample -Dexec.args="chicken rice"
```

The ordinary UI still starts with:

```sh
mvn -q compile exec:java -Dexec.mainClass=Main
```

The example searches and prints recipe IDs, titles, instruction counts, and source links. No live request was made during development because no personal key was supplied.

## Provider references

- Endpoints and authentication: https://spoonacular.com/food-api/docs
- Plan and quota information: https://spoonacular.com/food-api/pricing
- Attribution, storage, and caching conditions: https://spoonacular.com/food-api/terms

This implementation does not persist API responses or maintain a response cache. The provider terms require prior permission for caching and limit it to one hour. Meal plan persistence can store the user's recipe IDs and scheduling choices. UC4's eventual export/storage behavior should be checked against the team's API access terms.

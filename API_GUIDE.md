# Shared Spoonacular gateway

The API adapter is implemented; each use case can call the existing `RecipeCatalog` interface. The Swing app connects UC1 ingredient search and UC2 dietary/nutritional search to the shared gateway when a key is configured. UC3 persistence and UC4 exports remain implementation slots.

## Personal key configuration

Register directly with Spoonacular, then obtain your key from https://spoonacular.com/food-api/console.

In IntelliJ, open your application's run configuration and set the environment variable `SPOONACULAR_API_KEY` to your own key. Alternatively, set it in the terminal from which you start Maven/Java. `.env.example` documents the variable name; Java does not automatically load `.env`. Never put the real key into source files or commit it.

## Create ONE shared gateway at application startup

```java
RecipeCatalog recipes = SpoonacularRecipeCatalog.fromEnvironment();
MealPlanRepository plans = new InMemoryMealPlanRepository();

SearchInteractor uc1 = new SearchInteractor(recipes);
FilterViewModel filterModel = new FilterViewModel();
FilterPresenter filterPresenter = new FilterPresenter(filterModel);
FilterInteractor uc2 = new FilterInteractor(recipes, filterPresenter);
FilterController filterController = new FilterController(uc2, filterPresenter);
PlannerInteractor uc3 = new PlannerInteractor(plans, recipes);
ExportInteractor uc4 = new ExportInteractor(recipes, plans);
```

UC1 and UC2 are now assembled in `AppFrame` with one shared catalog. UC2 returns its output through `FilterOutputBoundary` to `FilterPresenter` and `FilterViewModel`; UC3 and UC4 still need their business implementations. Do not instantiate an adapter for every button click.

## Calls inside each use case

UC1 ingredient search:

```java
List<Recipe> matches = recipes.searchByIngredients(List.of("chicken", "rice"));
```

This makes one `findByIngredients` call plus one `informationBulk` call for full ingredients, instructions, and per-serving nutrition. No bulk call is made for empty results. The result limit defaults to five. The pantry list must contain at least one nonblank ingredient. Ingredient matching for a shopping list remains UC1 business logic, not an API-adapter responsibility.

UC2 searches by diet, nutrition, or both. It defaults to independent search and can optionally require the ingredients currently entered in Search:

```java
filterController.filter(new FilterInputData(
    Set.of("Vegetarian", "Dairy-free"),
    600.0, 20.0 // maximum kcal and minimum protein grams, per serving
));
```

Use an empty dietary tag set for nutrition-only searches, and null numerical limits for diet-only searches. Blank form fields become null. At least one effective condition is required, so an entirely blank search is rejected before any HTTP call. Zero is a valid bound; negative, NaN, and infinite bounds are rejected. Supported tags are `Vegetarian`, `Vegan`, `Gluten-free`, `Dairy-free`, `Nut-free`, and `High protein`; `Any diet` means no dietary restrictions. Multiple conditions are combined. `Nut-free` maps to peanut and tree-nut intolerances. Within UC2, `High protein` requires at least 25 g per serving, or a higher explicitly entered minimum. This preset is an application convention, not a Spoonacular diet label.

The interactor builds a `RecipeQuery` with an empty ingredient list by default. If **Use ingredients from Search** is selected, it normalizes and copies the current Search input into that query. These are required ingredients (`includeIngredients`), not a ranking preference; other ingredients may still be missing. The gateway performs a fresh combined API search, not filtering of the previous five UC1 results. A selected but empty pantry input is rejected. The interactor then calls `recipes.searchFiltered(query)`. It maps recipes to `FilterRecipeData` summaries inside `FilterOutputData`. Success (including no matches) and failure have separate presenter callbacks. Gateway errors are not disguised as empty results. The presenter formats unknown nutrition as `—` and keeps known zero values as zero.

Open the **Diet & Nutrition** tab to run UC2 independently. The Search tab contains only the UC1 ingredient search. Diet and nutrition controls appear only in Diet & Nutrition, so there is one clear entry for each search mode. Both use cases share the Results and Recipe details tabs. Independent UC2 searches display `—` in the Missing column. Optional combined searches compare required recipe ingredients with the submitted pantry snapshot using UC1-compatible name matching and display the missing count. The snapshot is also used for the missing-ingredient list in details; later Search edits do not change previously displayed results. Selecting a filtered result reuses UC1's detail lookup on a background worker; this additional lookup spends API quota. The shared planner accepts actual recipe IDs, but persistent meal plans and PDF/ICS exports still belong to UC3/UC4.

To opt into combined search programmatically:

```java
filterController.filter(new FilterInputData(
    Set.of("Dairy-free"), 600.0, 20.0,
    true, List.of("chicken", "rice")
));
```

The checkbox defaults off. There is only one ingredient input, in Search; the filter form shows a read-only preview. Checking it does not require running UC1 first. All selected dietary/nutritional conditions still apply. For example, required chicken plus Vegetarian can legitimately yield no results. The default result limit remains five.

Filter matching depends on provider data. No dietary option is an allergy guarantee.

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

RecipeCatalog search and lookup methods return the existing immutable `Recipe` entity (inside a list or Optional). `nutrition == null` means unavailable or incomplete macro data, and instructions may be empty. Nutrition amounts are per serving and are not divided again. Ingredient quantities are for the whole recipe; an unknown quantity is `Double.NaN`, and an unknown serving count is zero. Scale only when the quantity and serving count are known. `sourceName` and `sourceUrl` were added with getters and a compatible constructor overload so the UI and UC4 can retain original recipe attribution.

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

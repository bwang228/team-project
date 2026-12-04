# Project Name

## Team Information

### Team Members
- Brian QingJun Wang
- Xinyue Yin
- Mohammed Noorwali
- Sichen Wu

---

## Project Description

### Domain

Lifestyle \
Smart Recipe Finder is a personalized recipe recommendation application designed to help users decide what to cook based on their available ingredients, dietary restrictions, and nutritional goals.

---

## User Stories

### User Story 1
As a user, I want to enter the ingredients I have at home so that I can discover recipes I can make without purchasing many additional ingredients. 

### User Story 2
As a user, I want to specify my dietary restrictions and allergies, so that it can provide a specific recipe that fit my preference.
As a user, I want to specify nutritional targets, such as protein and carbohydrates amounts, so that I can find recipes that align with my fitness or dietary goals.

### User Story 3

As a user, I want to organize recipes into a weekly meal plan so that I can plan my meals in advance and manage my daily cooking schedule.

### User Story 4 

As a user, I want to view my meal plan or recipes as a pdf or shopping list.

---

## Use Cases

### Use Case 1 — Ingredient Search and Recipe Details

- **Input:** Submit available ingredients through `SearchController`.
- **Process:** `SearchInteractor` queries `RecipeCatalog`, identifies missing ingredients, and ranks recipes by missing ingredient count.
- **Output:** Display matching recipes, ingredients, cooking instructions, missing ingredients, and available nutrition.

### Use Case 2 — Dietary and Nutritional Search

- **Input:** Submit dietary restrictions, maximum calories, and/or minimum protein through `FilterController`, optionally including available ingredients.
- **Process:** `FilterInteractor` validates the conditions and searches through `RecipeCatalog`.
- **Output:** Display matching recipes with per-serving nutrition and allow local sorting by protein or calories.

### Use Case 3 — Weekly Meal Planning

- **Input:** Choose a week and request a meal assignment or removal for a date and meal type through `PlannerController`.
- **Process:** `PlannerInteractor` loads and updates the weekly plan through `MealPlanRepository`, validating newly assigned recipes through `RecipeCatalog`.
- **Output:** Display the updated weekly plan and preserve meal assignments and recipe titles between application sessions.

### Use Case 4 — PDF and Calendar Export

- **Input:** Select a recipe or weekly plan, an export type, and a destination through `ExportController`.
- **Process:** `ExportInteractor` retrieves the required recipe and plan data through shared interfaces and generates the selected file.
- **Output:** Save a recipe, nutrition, shopping-list, or weekly-plan PDF, or a weekly-plan ICS calendar file.

---

## Minimal Viable Product (MVP)

| Team Member | MVP Use Case |
|-------------|--------------|
| Brian | Use Case 2 |
| Xinyue | Use Case 4 |
| SiChen | Use Case 1 |
| Mohammed | Use Case 3、、 |
---

## Entities

The `entity` package contains the shared domain models used across the four use cases.

| Entity | Responsibility | Main data |
|---|---|---|
| `Recipe` | Represents a recipe returned by the recipe catalog. | ID, title, ingredients, instructions, nutrition, dietary tags, servings, and source name and URL. |
| `Ingredient` | Describes an ingredient required by a recipe. | Name, quantity, and unit. Quantities apply to the whole recipe. |
| `NutritionInfo` | Describes nutritional information per serving. | Calories in kcal; protein, carbohydrates, and fat in grams. |
| `MealPlan` | Groups the meals scheduled for one week. | Plan ID, Monday start date, and planned meals. |
| `PlannedMeal` | Assigns a recipe to a date and meal type. | Date, meal type, recipe ID, saved recipe title, and servings. |
| `MealType` | Defines the three supported meal slots. | `BREAKFAST`, `LUNCH`, and `DINNER`. |

A `Recipe` contains ingredients and may contain nutritional information. A `MealPlan` contains `PlannedMeal` entries. Each planned meal references a recipe by its provider-qualified ID, such as `spoonacular:645555`, and stores a title snapshot so that the name remains available after restarting the application. The entire `Recipe` object is not stored in the meal plan.

Missing nutritional information is represented by a null `Recipe.nutrition` value and displayed as `—`, rather than being treated as zero. Ingredient quantities and units are descriptive; pantry matching currently compares ingredient names rather than quantities.

---

## API Usage

**API Name:** Spoonacular Food API

**Documentation:** [Spoonacular API Documentation](https://spoonacular.com/food-api/docs)

**API key:** Obtain a personal key from the [Spoonacular Console](https://spoonacular.com/food-api/console), then configure the `SPOONACULAR_API_KEY` environment variable before launching the application. The adapter sends the key in the `x-api-key` request header. Keep the real key out of source code and version control.

### Shared API access

`AppFrame` creates one shared `SpoonacularRecipeCatalog`, which implements the `RecipeCatalog` interface. All four use cases receive this shared catalog through constructor injection. The catalog handles HTTP requests and converts JSON responses into the shared `Recipe` entity; the use cases do not construct provider-specific HTTP requests.

| Endpoint | Use in this application |
|---|---|
| `GET /recipes/findByIngredients` | UC1 searches for candidate recipes using the available ingredients. |
| `GET /recipes/informationBulk` | UC1 retrieves full recipe information for the returned candidates, including ingredients, instructions, and nutrition. This call is skipped when there are no candidates. |
| `GET /recipes/complexSearch` | UC2 searches using dietary and nutritional conditions, optionally combined with ingredients copied from Search. |
| `GET /recipes/{id}/information` | Retrieves selected recipe details, validates planner assignments, restores missing titles in older meal plans, and supplies data for exports. |

### API usage by use case

**UC1 — Ingredient search and recipe details:** `SearchInteractor` calls `RecipeCatalog.searchByIngredients()`. The adapter first requests `/recipes/findByIngredients`, then uses `/recipes/informationBulk` to retrieve the matching recipes' ingredients, instructions, and nutrition. The application ranks these recipes by missing ingredient count and calculates missing ingredient lists locally. The retrieved recipe data is reused to display UC1 recipe details.

**UC2 — Dietary and nutritional search:** `FilterInteractor` builds a `RecipeQuery` and calls `RecipeCatalog.searchFiltered()`, which requests `/recipes/complexSearch`. Dietary restrictions, maximum calories, and minimum protein are sent as search parameters. Selecting **Use ingredients from Search** also adds the current ingredient input to the request. Opening a filtered recipe retrieves its full details through `RecipeCatalog.findById()` and `/recipes/{id}/information`.

**UC3 — Meal planning:** `PlannerInteractor` uses `RecipeCatalog.findById()` to validate a recipe before assigning it to a meal slot and saves its ID and title with the schedule. Weekly plans are stored and loaded through `FileMealPlanRepository`; the application does not use Spoonacular's meal-planning endpoints. Saved titles can be displayed without another API lookup. Older entries without titles are restored through the recipe-information endpoint when possible. Removing a meal updates the local plan by date and meal type.

**UC4 — PDF and calendar exports:** `ExportInteractor` retrieves recipe information through `RecipeCatalog.findById()` for recipe, nutrition, and shopping-list PDFs. For weekly PDF and ICS exports, it reads the saved schedule through `MealPlanRepository` and looks up each distinct planned recipe for its details. Shopping-list comparison and PDF/ICS file generation are performed locally; Spoonacular supplies the recipe data rather than generating the exported files.

### Shared request behavior

The application returns up to five recipes per search by default. Sorting returned results is performed locally and makes no additional API requests. Search, recipe-detail lookup, planner validation, legacy title restoration, and exports can consume API quota.

HTTP requests run in Swing background workers to keep the interface responsive. The adapter reports authentication, quota, rate-limit, network, and response errors separately from an empty search result. Automated tests use test doubles and do not call the live Spoonacular API.

---

## Design Diagrams

The diagrams below describe the current implementation. Sequence diagrams show the main successful paths; validation and error handling are omitted for readability. Catalog calls use the injected `RecipeCatalog` interface, with `SpoonacularRecipeCatalog` as its current implementation.

### UML Class Diagram

#### Shared entities

```mermaid
classDiagram
    class Recipe {
        String id
        String title
        int servings
        String sourceName
        String sourceUrl
    }
    class Ingredient {
        String name
        double quantity
        String unit
    }
    class NutritionInfo {
        double calories
        double proteinGrams
        double carbsGrams
        double fatGrams
    }
    class MealPlan {
        String id
        LocalDate weekStart
    }
    class PlannedMeal {
        LocalDate date
        String recipeId
        String recipeTitle
        int servings
    }
    class MealType {
        <<enumeration>>
        BREAKFAST
        LUNCH
        DINNER
    }

    Recipe "1" *-- "0..*" Ingredient : ingredients
    Recipe "1" *-- "0..1" NutritionInfo : nutrition
    MealPlan "1" *-- "0..*" PlannedMeal : meals
    PlannedMeal --> MealType : mealType
    PlannedMeal ..> Recipe : references by ID
```

#### Use case and gateway dependencies

```mermaid
classDiagram
    class RecipeCatalog {
        <<interface>>
        searchByIngredients(ingredients)
        searchFiltered(query)
        findById(recipeId)
    }
    class MealPlanRepository {
        <<interface>>
        findById(planId)
        save(plan)
    }
    class FilterOutputBoundary {
        <<interface>>
        prepareSuccessView(outputData)
        prepareFailView(message)
    }

    SpoonacularRecipeCatalog ..|> RecipeCatalog
    FileMealPlanRepository ..|> MealPlanRepository
    SearchInteractor --> RecipeCatalog
    FilterInteractor --> RecipeCatalog
    PlannerInteractor --> RecipeCatalog
    ExportInteractor --> RecipeCatalog
    PlannerInteractor --> MealPlanRepository
    ExportInteractor --> MealPlanRepository
    FilterInteractor --> FilterOutputBoundary
    FilterPresenter ..|> FilterOutputBoundary
    FilterPresenter --> FilterViewModel
```

Views collect user input and display results. Controllers pass actions through use case input boundaries, and interactors apply the domain rules using the shared recipe and meal-plan interfaces. Data access adapters handle Spoonacular requests and local JSON persistence. `AppFrame` assembles the dependencies and connects the search, results, recipe details, meal planning, and export flows.

### Sequence Diagrams

#### UC1: Ingredient search

```mermaid
sequenceDiagram
    actor User
    participant V as SearchView
    participant C as SearchController
    participant I as SearchInteractor
    participant G as RecipeCatalog

    User->>V: Enter ingredients and select Find recipes
    V->>C: search(ingredients)
    C->>I: searchByIngredients(ingredients)
    I->>G: searchByIngredients(ingredients)
    G-->>I: Recipes
    I->>I: Rank by missing ingredient count
    I-->>C: Ranked recipes
    C-->>V: Ranked recipes
    V->>V: Prepare missing ingredient lists and display results
```

`SearchController` calls `SearchInteractor` through `SearchInputBoundary`. Missing ingredient lists are obtained through `SearchController.missingIngredients()`. `AppFrame` forwards the completed results to `ResultsView.showSearchResults()`.

#### UC2: Dietary and nutritional search

```mermaid
sequenceDiagram
    actor User
    participant V as FilterPanel
    participant C as FilterController
    participant I as FilterInteractor
    participant G as RecipeCatalog
    participant P as FilterPresenter
    participant VM as FilterViewModel

    User->>V: Select conditions and submit
    V->>C: filter(form values)
    C->>I: filter(inputData)
    I->>I: Validate conditions and build RecipeQuery
    I->>G: searchFiltered(query)
    G-->>I: Recipes
    I->>P: prepareSuccessView(outputData)
    P->>VM: showResults(rows, message)
```

`FilterController` calls the interactor through `FilterInputBoundary`. The interactor sends results through `FilterOutputBoundary` to the presenter. `AppFrame` observes the view-model update and calls `ResultsView.showFilteredResults(state)`.

#### UC3: Update a weekly meal plan

```mermaid
sequenceDiagram
    actor User
    participant V as PlannerView
    participant C as PlannerController
    participant I as PlannerInteractor
    participant R as MealPlanRepository
    participant G as RecipeCatalog

    User->>V: Assign or remove a meal
    V->>C: addRecipe(...) or removeRecipe(...)
    C->>I: Call through PlannerInputBoundary
    I->>R: findById(planId)
    R-->>I: MealPlan

    opt Assigning a recipe
        I->>G: findById(recipeId)
        G-->>I: Recipe
    end

    I->>I: Validate and update the meal slot
    I->>R: save(updatedPlan)
    I-->>C: Complete
    C-->>V: Complete
    V->>V: Reload through controller.getPlan() and display
```

The view submits meal assignments or removals through `PlannerController` and `PlannerInputBoundary`. `PlannerInteractor` updates the plan using `MealPlanRepository` and validates assigned recipes through `RecipeCatalog`. The view then reloads and displays the saved plan.

#### UC4: Export a recipe PDF

```mermaid
sequenceDiagram
    actor User
    participant V as AppFrame
    participant C as ExportController
    participant I as ExportInteractor
    participant G as RecipeCatalog

    User->>V: Select Recipe PDF and destination
    V->>C: recipePdf(recipeId, destination)
    C->>I: recipePdf(recipeId, destination)
    I->>G: findById(recipeId)
    G-->>I: Recipe
    I->>I: Build PDF content and call write(destination, lines)
    I-->>C: Exported file path
    C-->>V: Exported file path
    V-->>User: Display completion message
```

`ExportController` calls the interactor through `ExportInputBoundary`. Other export methods follow the same request-and-return path:

| Method | Export |
|---|---|
| `nutritionPdf()` | Recipe and nutrition PDF |
| `shoppingListPdf()` | Missing-ingredient shopping list PDF |
| `mealPlanPdf()` | Weekly meal-plan PDF |
| `mealPlanIcs()` | Weekly calendar ICS |

Weekly exports additionally load the saved plan through `MealPlanRepository.findById()` and retrieve the planned recipes through `RecipeCatalog.findById()`.

---

## How to Run

### Requirements

- JDK 11 or later.
- Apache Maven, or IntelliJ IDEA with Maven support.
- A desktop environment for the Java Swing interface.
- A personal Spoonacular API key and an internet connection for API-dependent features.

The entry point is `Main` in `src/main/java/Main.java`.

### Run from IntelliJ IDEA

1. Open the repository folder containing `pom.xml` and import it as a Maven project.
2. Set the project SDK to JDK 11 or later and allow Maven dependencies to resolve.
3. Open **Run > Edit Configurations** and add an **Application** configuration.
4. Set **Main class** to `Main`, select this project's module classpath, and set the working directory to the repository root.
5. Under **Modify options**, enable **Environment variables** if the field is hidden. Add `SPOONACULAR_API_KEY=YOUR_API_KEY`, replacing the placeholder with your own key.
6. Apply the configuration and run `Main`.

The environment variable must belong to the configuration used to launch the application. Java does not automatically load a `.env` file. Without the key, the interface can open, but search, planner, and export controllers are not connected in the current application setup.

### Run from a terminal

Open a terminal in the repository root. On macOS or Linux:

```bash
export SPOONACULAR_API_KEY="YOUR_API_KEY"
mvn compile exec:java -Dexec.mainClass=Main
```

On Windows PowerShell:

```powershell
$env:SPOONACULAR_API_KEY = "YOUR_API_KEY"
mvn compile exec:java "-Dexec.mainClass=Main"
```

### Use the application

1. **Search:** Enter comma-separated ingredients and select **Find recipes**. Results are ranked by missing ingredient count.
2. **Diet & Nutrition:** Select dietary options, enter maximum calories and/or minimum protein, and submit. Optionally select **Use ingredients from Search** to combine those conditions with the current ingredient input. No previous UC1 search is required.
3. **Results:** Select a row to view cooking instructions or add the recipe to the meal planner. UC2 results also provide local protein and calorie sorting; **Default order** restores the returned order.
4. **Recipe details:** View ingredients, instructions, available nutrition, and source information. Export a recipe PDF, nutrition PDF, or missing-ingredient shopping list PDF.
5. **Meal planner:** Choose a day and meal type to assign a selected recipe. To remove a meal, click its Breakfast, Lunch, or Dinner cell and select **Remove selected meal**. Use the week navigation buttons to view other weeks, or export the week as PDF or `.ics`.

### Run tests and build

Run automated tests without opening Swing windows:

```bash
mvn -Djava.awt.headless=true test
```

Compile, test, and package the application:

```bash
mvn -Djava.awt.headless=true package
```

Tests do not require a personal API key or make live Spoonacular requests. Start the application with `Main` through IntelliJ or the Maven command above; the build does not configure an executable JAR.

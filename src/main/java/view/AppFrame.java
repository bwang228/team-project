package view;

import data_access.SpoonacularRecipeCatalog;
import entity.Recipe;
import interface_adapter.FilterController;
import interface_adapter.FilterPresenter;
import interface_adapter.FilterViewModel;
import interface_adapter.SearchController;
import usecase.RecipeCatalog;
import usecase.RecipeDataAccessException;
import usecase.filter.FilterInteractor;
import usecase.search.SearchInteractor;
import data_access.FileMealPlanRepository;
import interface_adapter.PlannerController;
import usecase.MealPlanRepository;
import usecase.planner.PlannerInteractor;

import javax.swing.*;
import java.awt.*;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutionException;

/** Assembles UC1 and UC2 around one shared recipe gateway and shared result/detail views. */
public final class AppFrame extends JFrame {
    private final JTabbedPane tabs = new JTabbedPane();
    private final ResultsView results;
    private final DetailsView details;
    private final PlannerView planner;
    private final FilterPanel filters;
    private final SearchController searchController;
    private Map<Recipe, List<String>> missingIngredients = Collections.emptyMap();
    private Map<String, List<String>> filteredMissingIngredients = Collections.emptyMap();
    private long resultVersion;

    public AppFrame() {
        this(createCatalog());
    }

    private AppFrame(RecipeCatalog catalog) {
        this(catalog == null ? null : new SearchController(new SearchInteractor(catalog)), catalog);
    }

    /** Retained UC1 constructor for callers that inject their own search controller. */
    AppFrame(SearchController searchController) {
        this(searchController, null);
    }

    AppFrame(SearchController searchController, RecipeCatalog catalog) {
        super("Smart Recipe Finder");
        this.searchController = searchController;
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(1000, 700); setMinimumSize(new Dimension(760, 520));
        setLocationRelativeTo(null);
        UIManager.put("TabbedPane.selected", new Color(227, 241, 234));
        FilterViewModel filterModel = new FilterViewModel();
        FilterPresenter presenter = new FilterPresenter(filterModel);
        FilterController controller = catalog == null ? null
            : new FilterController(new FilterInteractor(catalog, presenter), presenter);
        SearchView search = new SearchView(searchController, new SearchView.SearchResultsListener() {
            @Override public void showResults(List<Recipe> recipes, Map<Recipe, List<String>> missingByRecipe) {
                showSearchResults(recipes, missingByRecipe);
            }
        });
        filters = new FilterPanel(controller, filterModel, search::getPantryIngredients);
        results = new ResultsView(this::showDetails, this::selectForPlanner,
            id -> loadFilteredRecipe(id, false), id -> loadFilteredRecipe(id, true));
        details = new DetailsView(this::pendingExport, this::selectForPlanner);

        MealPlanRepository plans = new FileMealPlanRepository();
        PlannerController plannerController = catalog == null ? null
                : new PlannerController(new PlannerInteractor(plans, catalog));

        planner = new PlannerView(plannerController, this::pendingExport);
        tabs.addTab("Search", search);
        tabs.addTab("Diet & Nutrition", filters);
        tabs.addTab("Results", results);
        tabs.addTab("Recipe details", details);
        tabs.addTab("Meal planner", planner);
        add(tabs);
        filterModel.addPropertyChangeListener(event -> {
            FilterViewModel.State state = (FilterViewModel.State) event.getNewValue();
            if (state.getStatus() == FilterViewModel.Status.SUCCESS) {
                Runnable display = () -> showFilterResults(state);
                if (SwingUtilities.isEventDispatchThread()) display.run();
                else SwingUtilities.invokeLater(display);
            }
        });
    }

    private static RecipeCatalog createCatalog() {
        String key = System.getenv("SPOONACULAR_API_KEY");
        return key == null || key.trim().isEmpty() ? null : SpoonacularRecipeCatalog.fromEnvironment();
    }

    private void showSearchResults(List<Recipe> recipes, Map<Recipe, List<String>> missingByRecipe) {
        resultVersion++;
        missingIngredients = missingByRecipe;
        filteredMissingIngredients = Collections.emptyMap();
        results.showSearchResults(recipes, missingByRecipe);
        tabs.setSelectedComponent(results);
    }

    private void showFilterResults(FilterViewModel.State state) {
        resultVersion++;
        missingIngredients = Collections.emptyMap();
        Map<String, List<String>> missingById = new HashMap<>();
        for (FilterViewModel.Row row : state.getRows()) {
            if (row.getMissingIngredients() != null) missingById.put(row.getRecipeId(), row.getMissingIngredients());
        }
        filteredMissingIngredients = Map.copyOf(missingById);
        results.showFilteredResults(state);
        tabs.setSelectedComponent(results);
    }

    private void showDetails(Recipe recipe) {
        details.showRecipeWithMissingIngredients(recipe, missingIngredients.get(recipe));
        tabs.setSelectedComponent(details);
    }

    /** Reuses UC1's detail lookup; network requests never run on the Event Dispatch Thread. */
    private void loadFilteredRecipe(String recipeId, boolean addToPlanner) {
        if (searchController == null) return;
        long version = resultVersion;
        List<String> missingSnapshot = filteredMissingIngredients.get(recipeId);
        results.setRecipeLoading(true);
        new SwingWorker<Recipe, Void>() {
            @Override protected Recipe doInBackground() { return searchController.details(recipeId); }
            @Override protected void done() {
                try {
                    Recipe recipe = get();
                    if (version != resultVersion) return;
                    if (addToPlanner) selectForPlanner(recipe);
                    else {
                        if (missingSnapshot == null) details.showRecipeWithoutPantry(recipe);
                        else details.showRecipeWithMissingIngredients(recipe, missingSnapshot);
                        tabs.setSelectedComponent(details);
                    }
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                    JOptionPane.showMessageDialog(AppFrame.this, "Recipe loading was interrupted.");
                } catch (ExecutionException exception) {
                    if (version != resultVersion) return;
                    Throwable cause = exception.getCause();
                    String message = cause instanceof IllegalArgumentException || cause instanceof RecipeDataAccessException
                        ? cause.getMessage() : "Could not load this recipe. Please try again.";
                    JOptionPane.showMessageDialog(AppFrame.this, message);
                } finally {
                    results.setRecipeLoading(false);
                }
            }
        }.execute();
    }

    private void selectForPlanner(Recipe recipe) {
        planner.selectRecipe(recipe);
        tabs.setSelectedComponent(planner);
    }

    private void pendingExport(String kind) {
        JOptionPane.showMessageDialog(this, kind + " is a UC4 implementation slot; no file was created.");
    }
}

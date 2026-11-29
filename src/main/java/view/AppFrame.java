package view;

import data_access.SpoonacularRecipeCatalog;
import entity.Recipe;
import interface_adapter.SearchController;
import usecase.RecipeCatalog;
import usecase.search.SearchInteractor;

import javax.swing.*;
import java.awt.*;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/** UI composition root for recipe search and the remaining preview screens. */
public final class AppFrame extends JFrame {
    private final JTabbedPane tabs = new JTabbedPane();
    private final ResultsView results;
    private final DetailsView details;
    private final PlannerView planner;
    private Map<Recipe, List<String>> missingIngredients = Collections.emptyMap();

    public AppFrame() {
        this(createSearchController());
    }

    AppFrame(SearchController searchController) {
        super("Smart Recipe Finder");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(1000, 670); setMinimumSize(new Dimension(760, 520));
        setLocationRelativeTo(null);
        UIManager.put("TabbedPane.selected", new Color(227, 241, 234));
        SearchView search = new SearchView(searchController, new SearchView.SearchResultsListener() {
            @Override
            public void showResults(List<Recipe> recipes, Map<Recipe, List<String>> missingByRecipe) {
                showSearchResults(recipes, missingByRecipe);
            }
        });
        results = new ResultsView(this::showDetails, this::selectForPlanner);
        details = new DetailsView(this::pendingExport, this::selectForPlanner);
        planner = new PlannerView(this::pendingExport);
        tabs.addTab("Search", search);
        tabs.addTab("Results", results);
        tabs.addTab("Recipe details", details);
        tabs.addTab("Meal planner", planner);
        add(tabs);
    }

    private static SearchController createSearchController() {
        String key = System.getenv("SPOONACULAR_API_KEY");
        if (key == null || key.trim().isEmpty()) {
            return null;
        }
        RecipeCatalog catalog = SpoonacularRecipeCatalog.fromEnvironment();
        return new SearchController(new SearchInteractor(catalog));
    }

    private void showSearchResults(List<Recipe> recipes, Map<Recipe, List<String>> missingByRecipe) {
        missingIngredients = missingByRecipe;
        results.showSearchResults(recipes, missingByRecipe);
        tabs.setSelectedComponent(results);
    }

    private void showDetails(Recipe recipe) {
        details.showRecipeWithMissingIngredients(recipe, missingIngredients.get(recipe));
        tabs.setSelectedComponent(details);
    }
    private void selectForPlanner(Recipe recipe) { planner.selectRecipe(recipe); tabs.setSelectedComponent(planner); }
    private void pendingExport(String kind) {
        JOptionPane.showMessageDialog(this, kind + " is a UC4 implementation slot; no file was created.");
    }
}

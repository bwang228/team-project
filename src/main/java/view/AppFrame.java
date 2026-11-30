package view;

import data_access.FileMealPlanRepository;
import data_access.SpoonacularRecipeCatalog;
import entity.Recipe;
import interface_adapter.ExportController;
import interface_adapter.FilterController;
import interface_adapter.FilterPresenter;
import interface_adapter.FilterViewModel;
import interface_adapter.PlannerController;
import interface_adapter.SearchController;
import usecase.MealPlanRepository;
import usecase.RecipeCatalog;
import usecase.RecipeDataAccessException;
import usecase.export.ExportInteractor;
import usecase.filter.FilterInteractor;
import usecase.planner.PlannerInteractor;
import usecase.search.SearchInteractor;

import javax.swing.*;
import java.awt.*;
import java.io.File;
import java.nio.file.Path;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutionException;
import java.util.function.Supplier;

/** Assembles UC1 and UC2 around one shared recipe gateway and shared result/detail views. */
public final class AppFrame extends JFrame {
    private final JTabbedPane tabs = new JTabbedPane();
    private final ResultsView results;
    private final DetailsView details;
    private final PlannerView planner;
    private final FilterPanel filters;
    private final SearchController searchController;
    private final ExportController exportController;
    private final Supplier<List<String>> pantryIngredients;
    private Recipe currentRecipe;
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
        this.pantryIngredients = search::getPantryIngredients;
        filters = new FilterPanel(controller, filterModel, pantryIngredients);
        results = new ResultsView(this::showDetails, this::selectForPlanner,
                id -> loadFilteredRecipe(id, false), id -> loadFilteredRecipe(id, true));
        details = new DetailsView(this::exportRecipePdf, this::selectForPlanner);

        MealPlanRepository plans = new FileMealPlanRepository();
        this.exportController = catalog == null ? null
                : new ExportController(new ExportInteractor(catalog, plans));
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
        currentRecipe = recipe;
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
                        currentRecipe = recipe;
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

    private void exportRecipePdf(String kind) {
        if (currentRecipe == null) {
            JOptionPane.showMessageDialog(this, "Open a recipe before exporting it.");
            return;
        }
        if (exportController == null) {
            JOptionPane.showMessageDialog(this, "Recipe export is unavailable because no recipe catalog is configured.");
            return;
        }

        String suggestedName = currentRecipe.getTitle().replaceAll("[^A-Za-z0-9._-]", "_");
        if ("Nutrition PDF".equals(kind)) suggestedName += "-nutrition";
        else if ("Shopping list PDF".equals(kind)) suggestedName += "-shopping-list";
        suggestedName += ".pdf";
        final Path outputPath = chooseExportPath(kind, suggestedName, "pdf");
        if (outputPath == null) return;
        final String recipeId = currentRecipe.getId();
        final List<String> pantrySnapshot = List.copyOf(pantryIngredients.get());

        new SwingWorker<Path, Void>() {
            @Override protected Path doInBackground() {
                if ("Recipe PDF".equals(kind)) return exportController.recipePdf(recipeId, outputPath);
                if ("Nutrition PDF".equals(kind)) return exportController.nutritionPdf(recipeId, outputPath);
                if ("Shopping list PDF".equals(kind)) {
                    return exportController.shoppingListPdf(recipeId, pantrySnapshot, outputPath);
                }
                throw new IllegalArgumentException("Unknown export type: " + kind);
            }

            @Override protected void done() {
                try {
                    JOptionPane.showMessageDialog(AppFrame.this, "PDF saved to " + get());
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                    JOptionPane.showMessageDialog(AppFrame.this, "PDF export was interrupted.");
                } catch (ExecutionException exception) {
                    Throwable cause = exception.getCause();
                    String message = cause == null || cause.getMessage() == null
                            ? "Could not create the PDF. Please try again." : cause.getMessage();
                    JOptionPane.showMessageDialog(AppFrame.this, message, "Export failed", JOptionPane.ERROR_MESSAGE);
                }
            }
        }.execute();
    }

    private void pendingExport(String kind) {
        final boolean calendarIcs = "Calendar .ics".equals(kind);
        if (!calendarIcs && !"Calendar PDF".equals(kind)) {
            JOptionPane.showMessageDialog(this, "Unknown export type: " + kind);
            return;
        }
        if (exportController == null) {
            JOptionPane.showMessageDialog(this, "Configure the recipe catalog before exporting a meal plan.");
            return;
        }
        final String planId = planner.getWeekStart().toString();
        final String extension = calendarIcs ? "ics" : "pdf";
        final Path outputPath = chooseExportPath(kind, "meal-plan-" + planId + "." + extension, extension);
        if (outputPath == null) return;
        new SwingWorker<Path, Void>() {
            @Override protected Path doInBackground() {
                return calendarIcs ? exportController.mealPlanIcs(planId, outputPath)
                    : exportController.mealPlanPdf(planId, outputPath);
            }

            @Override protected void done() {
                try {
                    JOptionPane.showMessageDialog(AppFrame.this, extension.toUpperCase(Locale.ROOT) + " saved to " + get());
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                    JOptionPane.showMessageDialog(AppFrame.this, "Calendar export was interrupted.");
                } catch (ExecutionException exception) {
                    Throwable cause = exception.getCause();
                    String message = cause == null || cause.getMessage() == null
                        ? "Could not export the meal plan. Please try again." : cause.getMessage();
                    JOptionPane.showMessageDialog(AppFrame.this, message, "Export failed", JOptionPane.ERROR_MESSAGE);
                }
            }
        }.execute();
    }

    private Path chooseExportPath(String kind, String suggestedName, String extension) {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Save " + kind);
        chooser.setFileFilter(new javax.swing.filechooser.FileNameExtensionFilter(
            "ics".equals(extension) ? "iCalendar files" : "PDF documents", extension));
        chooser.setSelectedFile(new File(suggestedName));
        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return null;
        Path destination = chooser.getSelectedFile().toPath();
        String fileName = destination.getFileName().toString();
        if (!fileName.toLowerCase(Locale.ROOT).endsWith("." + extension)) {
            destination = destination.resolveSibling(fileName + "." + extension);
        }
        if (java.nio.file.Files.isDirectory(destination)) {
            JOptionPane.showMessageDialog(this, "Choose a file, not a folder.");
            return null;
        }
        if (java.nio.file.Files.exists(destination) && JOptionPane.showConfirmDialog(this,
                "Replace the existing file?\n" + destination, "Replace file", JOptionPane.YES_NO_OPTION)
                != JOptionPane.YES_OPTION) return null;
        return destination;
    }
}

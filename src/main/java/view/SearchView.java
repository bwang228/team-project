package view;

import entity.Recipe;
import interface_adapter.SearchController;
import usecase.RecipeDataAccessException;

import javax.swing.*;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutionException;
import java.util.function.Consumer;

/** UC1 ingredient search. Dietary and nutritional searches have their own FilterPanel. */
public final class SearchView extends JPanel {

    interface SearchResultsListener {
        void showResults(List<Recipe> recipes, Map<Recipe, List<String>> missingIngredients);
    }

    private final JTextField pantry = new JTextField("tomato, pasta, rice", 32);
    private final JButton searchButton = new JButton("Find recipes");

    SearchView(SearchController controller, SearchResultsListener listener) {
        this(new Consumer<SearchView>() {
            @Override
            public void accept(SearchView view) {
                view.searchByIngredients(controller, listener);
            }
        });
    }

    public SearchView(Consumer<SearchView> onSearch) {
        setLayout(new BorderLayout(16, 16));
        setBorder(BorderFactory.createEmptyBorder(24, 24, 24, 24));

        JPanel fields = new JPanel(new GridBagLayout());

        GridBagConstraints c = new GridBagConstraints();

        c.insets = new Insets(8, 8, 8, 8); c.fill = GridBagConstraints.HORIZONTAL;
        c.gridx = 0; c.gridy = 0; fields.add(new JLabel("Ingredients you have"), c);
        c.gridx = 1; fields.add(pantry, c);
        searchButton.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent event) {
                onSearch.accept(SearchView.this);
            }
        });

        c.gridx = 1; c.gridy++; fields.add(searchButton, c);
        add(new JLabel("Find a recipe for your kitchen", SwingConstants.CENTER), BorderLayout.NORTH);
        add(new JScrollPane(fields), BorderLayout.CENTER);
        add(new JLabel("For dietary and nutritional searches, open the Diet & Nutrition tab."), BorderLayout.SOUTH);
    }

    private void searchByIngredients(SearchController controller, SearchResultsListener listener) {
        if (controller == null) {
            JOptionPane.showMessageDialog(this, "Set SPOONACULAR_API_KEY in your run configuration.");
            return;
        }

        List<String> ingredients = getPantryIngredients();
        setSearching(true);
        SwingWorker<List<Recipe>, Void> worker = new SwingWorker<List<Recipe>, Void>() {
            @Override
            protected List<Recipe> doInBackground() {
                return controller.search(ingredients);
            }

            @Override
            protected void done() {
                try {
                    List<Recipe> recipes = get();
                    Map<Recipe, List<String>> missingIngredients = new HashMap<>();
                    for (Recipe recipe : recipes) {
                        missingIngredients.put(recipe, controller.missingIngredients(recipe, ingredients));
                    }
                    listener.showResults(recipes, missingIngredients);
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                    JOptionPane.showMessageDialog(SearchView.this, "Recipe search was interrupted.");
                } catch (ExecutionException exception) {
                    Throwable cause = exception.getCause();
                    String message = "Could not search for recipes. Please try again.";
                    if (cause instanceof IllegalArgumentException || cause instanceof RecipeDataAccessException) {
                        message = cause.getMessage();
                    }
                    JOptionPane.showMessageDialog(SearchView.this, message);
                } finally {
                    setSearching(false);
                }
            }
        };
        worker.execute();
    }

    private void setSearching(boolean searching) {
        searchButton.setEnabled(!searching);
        if (searching) {
            searchButton.setText("Searching...");
        } else {
            searchButton.setText("Find recipes");
        }
    }

    public String getPantryText() {
        return pantry.getText();
    }

    public List<String> getPantryIngredients() {
        List<String> ingredients = new ArrayList<>();
        for (String entry : getPantryText().split(",")) {
            String ingredient = entry.trim();
            if (!ingredient.isEmpty()) {
                ingredients.add(ingredient);
            }
        }
        return ingredients;
    }

}

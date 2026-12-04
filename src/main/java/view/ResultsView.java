package view;

import entity.Recipe;
import interface_adapter.FilterViewModel;
import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;

/** Shared UC1/UC2 results. UC1 retains Recipe callbacks; UC2 uses stable recipe IDs. */
public final class ResultsView extends JPanel {
    private final DefaultTableModel model = new DefaultTableModel(
            new Object[]{"Recipe", "Diet", "Calories (kcal)", "Protein (g)", "Missing"}, 0) {
        @Override public boolean isCellEditable(int row, int col) { return false; }
    };
    private final JTable table = new JTable(model);
    private final JLabel summary = new JLabel("Search by ingredient or choose Diet & Nutrition.");
    private final JButton detailsButton = new JButton("View recipe & instructions");
    private final JButton planButton = new JButton("Add to meal planner");
    private final JPanel sortControls = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
    private final JComboBox<SortOrder> sortBy = new JComboBox<>(SortOrder.values());
    private List<Recipe> recipes = List.of();
    private List<FilterViewModel.Row> filteredRecipes;
    private List<FilterViewModel.Row> displayedFilteredRecipes = List.of();
    private String resultMessage = summary.getText();

    private enum SortOrder {
        DEFAULT("Default order", null, false),
        PROTEIN_HIGH("Protein: high to low", FilterViewModel.Row::getProteinValue, true),
        PROTEIN_LOW("Protein: low to high", FilterViewModel.Row::getProteinValue, false),
        CALORIES_LOW("Calories: low to high", FilterViewModel.Row::getCaloriesValue, false),
        CALORIES_HIGH("Calories: high to low", FilterViewModel.Row::getCaloriesValue, true);

        private final String label;
        private final Function<FilterViewModel.Row, Double> value;
        private final boolean descending;

        SortOrder(String label, Function<FilterViewModel.Row, Double> value, boolean descending) {
            this.label = label;
            this.value = value;
            this.descending = descending;
        }

        @Override public String toString() { return label; }
    }

    public ResultsView(Consumer<Recipe> onDetails, Consumer<Recipe> onPlan) {
        this(onDetails, onPlan, null, null);
    }

    public ResultsView(Consumer<Recipe> onDetails, Consumer<Recipe> onPlan,
                       Consumer<String> onFilteredDetails, Consumer<String> onFilteredPlan) {
        setLayout(new BorderLayout(12, 12));
        setBorder(BorderFactory.createEmptyBorder(18, 18, 18, 18));
        JPanel header = new JPanel(new BorderLayout(0, 10));
        header.add(summary, BorderLayout.NORTH);
        JLabel sortLabel = new JLabel("Sort by: ");
        sortLabel.setLabelFor(sortBy);
        sortBy.setName("results.uc2Sort");
        sortBy.setToolTipText("Sort only the returned recipes. Missing nutrition values appear last.");
        sortControls.add(sortLabel);
        sortControls.add(sortBy);
        sortControls.setVisible(false);
        header.add(sortControls, BorderLayout.SOUTH);
        add(header, BorderLayout.NORTH);
        sortBy.addActionListener(event -> sortFilteredRows());
        table.setRowHeight(32);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        add(new JScrollPane(table), BorderLayout.CENTER);
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        detailsButton.addActionListener(event -> select(onDetails, onFilteredDetails));
        planButton.addActionListener(event -> select(onPlan, onFilteredPlan));
        actions.add(detailsButton); actions.add(planButton); add(actions, BorderLayout.SOUTH);
        setRecipeLoading(false);
    }

    public void showRecipes(List<Recipe> recipes, List<String> pantry) {
        prepareRows(recipes);
        for (Recipe recipe : recipes) {
            long missing = recipe.getIngredients().stream().filter(i -> pantry.stream()
                .noneMatch(p -> p.equalsIgnoreCase(i.getName()))).count();
            addRecipeRow(recipe, missing);
        }
        setRecipeLoading(false);
    }

    void showSearchResults(List<Recipe> recipes, Map<Recipe, List<String>> missingIngredients) {
        prepareRows(recipes);
        for (Recipe recipe : recipes) addRecipeRow(recipe, missingIngredients.get(recipe).size());
        setRecipeLoading(false);
    }

    void showFilteredResults(FilterViewModel.State state) {
        recipes = List.of();
        filteredRecipes = state.getRows();
        resultMessage = state.getMessage();
        table.clearSelection();
        sortControls.setVisible(true);
        // A new result set starts in catalog order; sorting never performs another search.
        if (sortBy.getSelectedItem() == SortOrder.DEFAULT) sortFilteredRows();
        else sortBy.setSelectedItem(SortOrder.DEFAULT);
        setRecipeLoading(false);
    }

    private void sortFilteredRows() {
        if (filteredRecipes == null) return;
        int selected = table.getSelectedRow();
        String selectedId = selected < 0 ? null
            : displayedFilteredRecipes.get(table.convertRowIndexToModel(selected)).getRecipeId();
        List<FilterViewModel.Row> sorted = new ArrayList<>(filteredRecipes);
        SortOrder order = (SortOrder) sortBy.getSelectedItem();
        if (order != null && order.value != null) {
            Comparator<Double> numbers = order.descending ? Comparator.reverseOrder() : Comparator.naturalOrder();
            sorted.sort(Comparator.comparing(order.value, Comparator.nullsLast(numbers)));
        }
        displayedFilteredRecipes = List.copyOf(sorted);
        model.setRowCount(0);
        for (FilterViewModel.Row row : displayedFilteredRecipes) {
            model.addRow(new Object[]{row.getTitle(), row.getDietaryTags(), row.getCalories(), row.getProtein(),
                row.getMissingIngredients() == null ? "—" : row.getMissingIngredients().size()});
        }
        for (int index = 0; index < displayedFilteredRecipes.size(); index++) {
            if (displayedFilteredRecipes.get(index).getRecipeId().equals(selectedId)) {
                table.setRowSelectionInterval(index, index);
                break;
            }
        }
    }

    private void prepareRows(List<Recipe> recipes) {
        this.recipes = List.copyOf(recipes);
        filteredRecipes = null;
        displayedFilteredRecipes = List.of();
        sortControls.setVisible(false);
        resultMessage = recipes.isEmpty() ? "No recipes found."
            : "Recipe results — select a row to view or plan. Nutrition is per serving.";
        model.setRowCount(0);
    }

    private void addRecipeRow(Recipe recipe, long missing) {
        model.addRow(new Object[]{recipe.getTitle(), String.join(", ", recipe.getDietaryTags()),
            recipe.getNutrition() == null ? "—" : recipe.getNutrition().getCalories(),
            recipe.getNutrition() == null ? "—" : recipe.getNutrition().getProteinGrams(), missing});
    }

    void setRecipeLoading(boolean loading) {
        String message = loading ? "Loading recipe details..." : resultMessage;
        summary.setText("<html>" + message.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;") + "</html>");
        summary.setToolTipText(message);
        detailsButton.setEnabled(!loading && model.getRowCount() > 0);
        planButton.setEnabled(!loading && model.getRowCount() > 0);
        sortBy.setEnabled(!loading && filteredRecipes != null && model.getRowCount() > 0);
    }

    private void select(Consumer<Recipe> onRecipe, Consumer<String> onFilteredId) {
        int selected = table.getSelectedRow();
        if (selected < 0) { JOptionPane.showMessageDialog(this, "Select a recipe first."); return; }
        int row = table.convertRowIndexToModel(selected);
        if (filteredRecipes == null) onRecipe.accept(recipes.get(row));
        else if (onFilteredId != null) onFilteredId.accept(displayedFilteredRecipes.get(row).getRecipeId());
    }
}

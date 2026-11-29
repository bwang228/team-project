package view;

import entity.Recipe;
import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

public final class ResultsView extends JPanel {
    private final DefaultTableModel model = new DefaultTableModel(new Object[]{"Recipe", "Diet", "Calories", "Protein", "Missing"}, 0) {
        @Override public boolean isCellEditable(int row, int col) { return false; }
    };
    private final JTable table = new JTable(model);
    private final JLabel summary = new JLabel("Search by ingredient to see results.");
    private List<Recipe> recipes = List.of();

    public ResultsView(Consumer<Recipe> onDetails, Consumer<Recipe> onPlan) {
        setLayout(new BorderLayout(12, 12));
        setBorder(BorderFactory.createEmptyBorder(18, 18, 18, 18));
        add(summary, BorderLayout.NORTH);
        table.setRowHeight(32);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        add(new JScrollPane(table), BorderLayout.CENTER);
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        JButton details = new JButton("View recipe & instructions");
        details.addActionListener(e -> selected().ifPresent(onDetails));
        JButton plan = new JButton("Add to meal planner");
        plan.addActionListener(e -> selected().ifPresent(onPlan));
        actions.add(details); actions.add(plan); add(actions, BorderLayout.SOUTH);
    }
    public void showRecipes(List<Recipe> recipes, List<String> pantry) {
        prepareRows(recipes);
        for (Recipe recipe : recipes) {
            long missing = recipe.getIngredients().stream().filter(i -> pantry.stream()
                .noneMatch(p -> p.equalsIgnoreCase(i.getName()))).count();
            addRecipeRow(recipe, missing);
        }
    }

    void showSearchResults(List<Recipe> recipes, Map<Recipe, List<String>> missingIngredients) {
        prepareRows(recipes);
        for (Recipe recipe : recipes) {
            addRecipeRow(recipe, missingIngredients.get(recipe).size());
        }
    }

    private void prepareRows(List<Recipe> recipes) {
        this.recipes = List.copyOf(recipes);
        if (recipes.isEmpty()) {
            summary.setText("No recipes found.");
        } else {
            summary.setText("Recipe results — select a row to view or plan");
        }
        model.setRowCount(0);
    }

    private void addRecipeRow(Recipe recipe, long missing) {
        model.addRow(new Object[]{recipe.getTitle(), String.join(", ", recipe.getDietaryTags()),
            recipe.getNutrition() == null ? "—" : recipe.getNutrition().getCalories(),
            recipe.getNutrition() == null ? "—" : recipe.getNutrition().getProteinGrams(), missing});
    }
    private java.util.Optional<Recipe> selected() {
        int row = table.getSelectedRow();
        if (row < 0) { JOptionPane.showMessageDialog(this, "Select a recipe first."); return java.util.Optional.empty(); }
        return java.util.Optional.of(recipes.get(table.convertRowIndexToModel(row)));
    }
}

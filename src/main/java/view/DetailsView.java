package view;

import entity.Ingredient;
import entity.Recipe;
import javax.swing.*;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

public final class DetailsView extends JPanel {
    private final JTextArea text = new JTextArea();
    private Recipe recipe;
    public DetailsView(Consumer<String> onExport, Consumer<Recipe> onPlan) {
        setLayout(new BorderLayout(12, 12));
        setBorder(BorderFactory.createEmptyBorder(18, 18, 18, 18));
        text.setEditable(false); text.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 14));
        add(new JScrollPane(text), BorderLayout.CENTER);
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        for (String label : List.of("Recipe PDF", "Nutrition PDF", "Shopping list PDF")) {
            JButton b = new JButton(label);
            b.addActionListener(e -> onExport.accept(label)); buttons.add(b);
        }
        JButton plan = new JButton("Add to meal planner");
        plan.addActionListener(e -> { if (recipe != null) onPlan.accept(recipe); });
        buttons.add(plan); add(buttons, BorderLayout.SOUTH);
    }
    public void showRecipe(Recipe recipe, List<String> pantry) {
        List<String> missingIngredients = new ArrayList<>();
        for (Ingredient ingredient : recipe.getIngredients()) {
            boolean available = false;
            for (String name : pantry) {
                if (name.equalsIgnoreCase(ingredient.getName())) {
                    available = true;
                    break;
                }
            }
            if (!available) {
                missingIngredients.add(ingredient.getName());
            }
        }
        showRecipeWithMissingIngredients(recipe, missingIngredients);
    }

    /** UC2 has no pantry inventory, so missing ingredients have not been assessed. */
    void showRecipeWithoutPantry(Recipe recipe) {
        showRecipeWithMissingIngredients(recipe, null);
    }

    void showRecipeWithMissingIngredients(Recipe recipe, List<String> missingIngredients) {
        this.recipe = recipe;
        StringBuilder b = new StringBuilder(recipe.getTitle()).append("\n\nIngredients\n");
        for (Ingredient ingredient : recipe.getIngredients()) {
            b.append("• ").append(ingredient).append("\n");
        }
        if (missingIngredients != null) {
            b.append("\nMissing from pantry\n");
            if (missingIngredients.isEmpty()) b.append("None\n");
            for (String name : missingIngredients) b.append("• ").append(name).append("\n");
        }
        b.append("\nInstructions\n");
        if (recipe.getInstructions().isEmpty()) {
            b.append("Instructions are unavailable.\n");
        }
        for (int i = 0; i < recipe.getInstructions().size(); i++) b.append(i + 1).append(". ").append(recipe.getInstructions().get(i)).append("\n");
        if (recipe.getNutrition() != null) b.append("\nPer serving: ").append(recipe.getNutrition().getCalories())
            .append(" kcal | protein ").append(recipe.getNutrition().getProteinGrams()).append(" g | carbs ")
            .append(recipe.getNutrition().getCarbsGrams()).append(" g | fat ").append(recipe.getNutrition().getFatGrams()).append(" g");
        if (recipe.getNutrition() == null) b.append("\nNutrition per serving is unavailable.\n");
        if (!recipe.getSourceUrl().isEmpty()) b.append("\n\nSource: ").append(recipe.getSourceName())
            .append("\n").append(recipe.getSourceUrl());
        text.setText(b.toString()); text.setCaretPosition(0);
    }
}

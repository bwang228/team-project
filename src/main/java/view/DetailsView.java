package view;

import entity.Recipe;
import javax.swing.*;
import java.awt.*;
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
        this.recipe = recipe;
        StringBuilder b = new StringBuilder(recipe.getTitle()).append("\n\nIngredients\n");
        recipe.getIngredients().forEach(i -> b.append("• ").append(i).append("\n"));
        b.append("\nMissing from pantry\n");
        recipe.getIngredients().stream().filter(i -> pantry.stream().noneMatch(p -> p.equalsIgnoreCase(i.getName())))
            .forEach(i -> b.append("• ").append(i.getName()).append("\n"));
        b.append("\nInstructions\n");
        for (int i = 0; i < recipe.getInstructions().size(); i++) b.append(i + 1).append(". ").append(recipe.getInstructions().get(i)).append("\n");
        if (recipe.getNutrition() != null) b.append("\nPer serving: ").append(recipe.getNutrition().getCalories())
            .append(" kcal | protein ").append(recipe.getNutrition().getProteinGrams()).append(" g | carbs ")
            .append(recipe.getNutrition().getCarbsGrams()).append(" g | fat ").append(recipe.getNutrition().getFatGrams()).append(" g");
        text.setText(b.toString()); text.setCaretPosition(0);
    }
}

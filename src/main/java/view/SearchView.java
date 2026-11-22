package view;

import javax.swing.*;
import java.awt.*;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

/** Shared search form; UC1 handles ingredients and UC2 handles dietary/nutrition filters. */
public final class SearchView extends JPanel {
    private final JTextField pantry = new JTextField("tomato, pasta, rice", 32);
    private final JCheckBox anyDiet = new JCheckBox("Any diet", true);
    private final List<JCheckBox> dietaryOptions = new ArrayList<>();
    private final JTextField maxCalories = new JTextField(8);
    private final JTextField minProtein = new JTextField(8);

    public SearchView(Consumer<SearchView> onSearch) {
        setLayout(new BorderLayout(16, 16));
        setBorder(BorderFactory.createEmptyBorder(24, 24, 24, 24));
        JPanel fields = new JPanel(new GridBagLayout());
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(8, 8, 8, 8); c.fill = GridBagConstraints.HORIZONTAL;
        c.gridx = 0; c.gridy = 0; fields.add(new JLabel("Ingredients you have"), c);
        c.gridx = 1; fields.add(pantry, c);
        c.gridx = 0; c.gridy++; fields.add(new JLabel("Diet (select multiple)"), c);
        c.gridx = 1; fields.add(createDietPanel(), c);
        c.gridx = 0; c.gridy++; fields.add(new JLabel("Max calories / serving"), c);
        c.gridx = 1; fields.add(maxCalories, c);
        c.gridx = 0; c.gridy++; fields.add(new JLabel("Min protein (g) / serving"), c);
        c.gridx = 1; fields.add(minProtein, c);
        JButton button = new JButton("Find recipes");
        button.addActionListener(e -> onSearch.accept(this));
        c.gridx = 1; c.gridy++; fields.add(button, c);
        add(new JLabel("Find a recipe for your kitchen", SwingConstants.CENTER), BorderLayout.NORTH);
        add(fields, BorderLayout.CENTER);
        add(new JLabel("Preview uses sample recipes. Search and filters will connect to UC1 and UC2."), BorderLayout.SOUTH);
    }
    public String getPantryText() { return pantry.getText(); }
    /** Empty tags mean no dietary restriction. Pass this set directly to RecipeQuery. */
    public Set<String> getDietaryTags() {
        Set<String> selected = new LinkedHashSet<>();
        for (JCheckBox option : dietaryOptions) {
            if (option.isSelected()) selected.add(option.getText());
        }
        return Set.copyOf(selected);
    }

    private JPanel createDietPanel() {
        JPanel options = new JPanel(new GridLayout(0, 2, 8, 4));
        options.add(anyDiet);
        anyDiet.addActionListener(e -> {
            if (anyDiet.isSelected()) dietaryOptions.forEach(option -> option.setSelected(false));
            else anyDiet.setSelected(dietaryOptions.stream().noneMatch(JCheckBox::isSelected));
        });
        for (String label : List.of("Vegetarian", "Vegan", "Gluten-free", "Dairy-free", "Nut-free", "High protein")) {
            JCheckBox option = new JCheckBox(label);
            option.addActionListener(e ->
                anyDiet.setSelected(dietaryOptions.stream().noneMatch(JCheckBox::isSelected)));
            dietaryOptions.add(option);
            options.add(option);
        }
        return options;
    }
    public String getMaxCaloriesText() { return maxCalories.getText(); }
    public String getMinProteinText() { return minProtein.getText(); }
}

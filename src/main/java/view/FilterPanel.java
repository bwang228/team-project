package view;

import interface_adapter.FilterController;
import interface_adapter.FilterViewModel;

import javax.swing.*;
import java.awt.*;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.util.Set;
import java.util.concurrent.ExecutionException;

/** UC2 form supporting independent search or required ingredients copied from Search. */
public final class FilterPanel extends JPanel {
    private final Supplier<List<String>> pantrySource;
    private final JCheckBox usePantry = new JCheckBox("Use ingredients from Search");
    private final JTextArea pantryPreview = new JTextArea(2, 24);
    private final FilterController controller;
    private final FilterViewModel viewModel;
    private final Map<String, JCheckBox> dietaryOptions = new LinkedHashMap<>();
    private final JCheckBox anyDiet = new JCheckBox("Any diet", true);
    private final JTextField maxCalories = new JTextField(12);
    private final JTextField minProtein = new JTextField(12);
    private final JButton filterButton = new JButton("Find matching recipes");
    private final JLabel status = new JLabel();

    public FilterPanel(FilterController controller, FilterViewModel viewModel) {
        this(controller, viewModel, List::of);
    }

    public FilterPanel(FilterController controller, FilterViewModel viewModel, Supplier<List<String>> pantrySource) {
        this.pantrySource = Objects.requireNonNull(pantrySource, "pantrySource");
        this.controller = controller;
        this.viewModel = viewModel;
        setLayout(new BorderLayout(16, 16));
        setBorder(BorderFactory.createEmptyBorder(24, 24, 24, 24));
        add(new JLabel("Find recipes by diet and nutrition", SwingConstants.CENTER), BorderLayout.NORTH);

        JPanel form = new JPanel(new GridBagLayout());
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(8, 8, 8, 8);
        c.anchor = GridBagConstraints.WEST;
        c.fill = GridBagConstraints.HORIZONTAL;
        usePantry.setName("filter.usePantry");
        usePantry.addActionListener(event -> refreshPantryPreview());
        pantryPreview.setName("filter.pantryPreview");
        pantryPreview.setEditable(false);
        pantryPreview.setLineWrap(true);
        pantryPreview.setWrapStyleWord(true);
        pantryPreview.setOpaque(false);
        pantryPreview.setFont(UIManager.getFont("Label.font"));
        addField(form, c, 0, "Ingredients", usePantry);
        addField(form, c, 1, "Search input", pantryPreview);
        addField(form, c, 2, "Diet (select multiple)", createDietOptions());
        maxCalories.setName("filter.maxCalories");
        minProtein.setName("filter.minProtein");
        maxCalories.getAccessibleContext().setAccessibleName("Maximum calories per serving");
        minProtein.getAccessibleContext().setAccessibleName("Minimum protein grams per serving");
        addField(form, c, 3, "Max calories / serving (kcal)", maxCalories);
        addField(form, c, 4, "Min protein / serving (g)", minProtein);
        c.gridx = 1; c.gridy = 5;
        form.add(new JLabel("Leave a nutritional field blank for no limit."), c);
        c.gridy = 6;
        form.add(new JLabel("High protein: at least 25 g per serving."), c);
        minProtein.setToolTipText("High protein uses 25 g or your higher entered minimum.");
        c.gridy = 7;
        form.add(new JLabel("All listed ingredients are required; others may be needed."), c);
        filterButton.setName("filter.submit");
        filterButton.addActionListener(event -> startFiltering());
        add(new JScrollPane(form), BorderLayout.CENTER);
        JPanel footer = new JPanel(new BorderLayout(8, 8));
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        actions.add(filterButton);
        footer.add(actions, BorderLayout.NORTH);
        status.setName("filter.status");
        footer.add(status, BorderLayout.SOUTH);
        add(footer, BorderLayout.SOUTH);

        viewModel.addPropertyChangeListener(event -> {
            FilterViewModel.State state = (FilterViewModel.State) event.getNewValue();
            if (SwingUtilities.isEventDispatchThread()) render(state);
            else SwingUtilities.invokeLater(() -> render(state));
        });
        addComponentListener(new ComponentAdapter() {
            @Override public void componentShown(ComponentEvent event) {
                if (viewModel.getState().getStatus() != FilterViewModel.Status.LOADING) refreshPantryPreview();
            }
        });
        refreshPantryPreview();
        render(viewModel.getState());
    }

    private void addField(JPanel panel, GridBagConstraints c, int row, String label, JComponent input) {
        c.gridy = row; c.gridx = 0;
        panel.add(new JLabel(label), c);
        c.gridx = 1;
        panel.add(input, c);
    }

    private JPanel createDietOptions() {
        JPanel options = new JPanel(new GridLayout(0, 2, 8, 4));
        anyDiet.setName("filter.Any diet");
        options.add(anyDiet);
        anyDiet.addActionListener(event -> {
            if (anyDiet.isSelected()) dietaryOptions.values().forEach(option -> option.setSelected(false));
            else anyDiet.setSelected(selectedTags().isEmpty());
        });
        for (String label : new String[]{"Vegetarian", "Vegan", "Gluten-free", "Dairy-free", "Nut-free", "High protein"}) {
            JCheckBox option = new JCheckBox(label);
            option.setName("filter." + label);
            option.addActionListener(event -> anyDiet.setSelected(selectedTags().isEmpty()));
            dietaryOptions.put(label, option);
            options.add(option);
        }
        return options;
    }

    private Set<String> selectedTags() {
        Set<String> selected = new LinkedHashSet<>();
        dietaryOptions.forEach((tag, option) -> { if (option.isSelected()) selected.add(tag); });
        return Set.copyOf(selected);
    }

    /** Prefills the standalone filter form and starts a search. */
    public void searchWithConditions(Set<String> tags, String calories, String protein) {
        if (viewModel.getState().getStatus() == FilterViewModel.Status.LOADING) return;
        dietaryOptions.forEach((tag, option) -> option.setSelected(tags.contains(tag)));
        anyDiet.setSelected(selectedTags().isEmpty());
        maxCalories.setText(calories);
        minProtein.setText(protein);
        startFiltering();
    }

    private void refreshPantryPreview() {
        showPantryPreview(usePantry.isSelected() ? List.copyOf(pantrySource.get()) : List.of());
    }

    private void showPantryPreview(List<String> ingredients) {
        pantryPreview.setText(!usePantry.isSelected() ? "Independent search — no ingredients applied."
            : ingredients.isEmpty() ? "No ingredients entered. Add them in the Search tab first."
            : String.join(", ", ingredients));
    }

    private void startFiltering() {
        if (controller == null || viewModel.getState().getStatus() == FilterViewModel.Status.LOADING) return;
        Set<String> tags = selectedTags();
        String calories = maxCalories.getText();
        String protein = minProtein.getText();
        boolean useIngredients = usePantry.isSelected();
        // Read UI state on the EDT, once per request. Later Search edits cannot change this request.
        List<String> ingredients = useIngredients ? List.copyOf(pantrySource.get()) : List.of();
        showPantryPreview(ingredients);
        viewModel.startSearch();
        new SwingWorker<Void, Void>() {
            @Override protected Void doInBackground() {
                controller.filter(tags, calories, protein, useIngredients, ingredients);
                return null;
            }
            @Override protected void done() {
                try {
                    get();
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                    viewModel.showError("Recipe filtering was interrupted.");
                } catch (ExecutionException exception) {
                    viewModel.showError("Could not filter recipes. Please try again.");
                }
            }
        }.execute();
    }

    private void render(FilterViewModel.State state) {
        boolean enabled = state.getStatus() != FilterViewModel.Status.LOADING;
        filterButton.setEnabled(enabled && controller != null);
        filterButton.setText(enabled ? "Find matching recipes" : "Filtering...");
        usePantry.setEnabled(enabled);
        anyDiet.setEnabled(enabled);
        dietaryOptions.values().forEach(option -> option.setEnabled(enabled));
        maxCalories.setEnabled(enabled);
        minProtein.setEnabled(enabled);
        status.setForeground(state.getStatus() == FilterViewModel.Status.ERROR ? new Color(165, 35, 35) : Color.DARK_GRAY);
        status.setText(controller == null ? "Set SPOONACULAR_API_KEY in your run configuration and restart the app."
            : state.getMessage());
    }
}

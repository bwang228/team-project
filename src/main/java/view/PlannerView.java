package view;

import entity.MealPlan;
import entity.MealType;
import entity.PlannedMeal;
import entity.Recipe;
import interface_adapter.PlannerController;
import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.function.Consumer;

/** Displays weekly plans and delegates changes to the planner controller. */
public final class PlannerView extends JPanel {
    private LocalDate monday = LocalDate.now().with(DayOfWeek.MONDAY);
    private final PlannerController controller;
    private final Map<String, String> titles = new HashMap<>();
    private final DefaultTableModel model = new DefaultTableModel(
            new Object[]{"Day", "Breakfast", "Lunch", "Dinner"}, 0) {
        @Override public boolean isCellEditable(int r, int c) { return false; }
    };
    private final JTable table = new JTable(model);
    private final JComboBox<Recipe> recipes = new JComboBox<>();
    private final JComboBox<MealType> mealType = new JComboBox<>(MealType.values());
    private final JButton assign = new JButton("Assign to selected day");
    private final JButton remove = new JButton("Remove selected meal");
    private final JButton previous = new JButton("Previous week");
    private final JButton next = new JButton("Next week");
    private final JButton pdf = new JButton("Export calendar PDF");
    private final JButton ics = new JButton("Export calendar .ics");
    private final JLabel heading = new JLabel();
    private boolean busy;
    private boolean loaded;

    /** Retains compatibility until AppFrame injects the real controller. */
    public PlannerView(Consumer<String> onExport) {
        this(null, onExport);
    }

    public PlannerView(PlannerController controller, Consumer<String> onExport) {
        this.controller = controller;
        setLayout(new BorderLayout(12, 12));
        setBorder(BorderFactory.createEmptyBorder(18, 18, 18, 18));
        JPanel header = new JPanel(new BorderLayout());
        header.add(heading, BorderLayout.CENTER);
        JPanel navigation = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        navigation.add(previous); navigation.add(next);
        header.add(navigation, BorderLayout.EAST);
        add(header, BorderLayout.NORTH);
        table.setRowHeight(58);
        table.setCellSelectionEnabled(true);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.getColumnModel().getSelectionModel().setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.getSelectionModel().addListSelectionListener(event -> {
            if (!event.getValueIsAdjusting()) syncMealTypeToSelection();
        });
        table.getColumnModel().getSelectionModel().addListSelectionListener(event -> {
            if (!event.getValueIsAdjusting()) syncMealTypeToSelection();
        });
        remove.setToolTipText("Select a breakfast, lunch or dinner cell to remove that meal.");
        add(new JScrollPane(table), BorderLayout.CENTER);
        JPanel bottom = new JPanel(new BorderLayout());
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT));
        actions.add(new JLabel("Recipe")); actions.add(recipes);
        actions.add(new JLabel("Meal")); actions.add(mealType);
        actions.add(assign); actions.add(remove);
        bottom.add(actions, BorderLayout.NORTH);
        JPanel export = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        pdf.addActionListener(e -> onExport.accept("Calendar PDF"));
        ics.addActionListener(e -> onExport.accept("Calendar .ics"));
        export.add(pdf); export.add(ics);
        bottom.add(export, BorderLayout.SOUTH);
        add(bottom, BorderLayout.SOUTH);
        assign.addActionListener(e -> changeMeal(false));
        remove.addActionListener(e -> changeMeal(true));
        previous.addActionListener(e -> navigate(-1));
        next.addActionListener(e -> navigate(1));
        resetRows();
        updateControls();
        if (controller != null) loadWeek();
    }

    public void selectRecipe(Recipe recipe) {
        titles.put(recipe.getId(), recipe.getTitle());
        for (int i = 0; i < recipes.getItemCount(); i++) {
            if (recipes.getItemAt(i).getId().equals(recipe.getId())) {
                recipes.setSelectedIndex(i);
                return;
            }
        }
        recipes.addItem(recipe);
        recipes.setSelectedItem(recipe);
    }

    public LocalDate getWeekStart() { return monday; }

    private void navigate(int weeks) {
        if (busy) return;
        monday = monday.plusWeeks(weeks);
        resetRows();
        loadWeek();
    }

    private void resetRows() {
        loaded = false;
        heading.setText("Weekly meal planner — " + monday
                + (controller == null ? " (not connected)" : ""));
        model.setRowCount(0);
        for (int day = 0; day < 7; day++) {
            model.addRow(new Object[]{monday.plusDays(day).format(
                    DateTimeFormatter.ofPattern("EEE, MMM d")), "", "", ""});
        }
    }

    private void loadWeek() {
        String id = monday.toString();
        runTask(() -> controller.getPlan(id));
    }

    private void changeMeal(boolean deleting) {
        if (busy || !loaded) return;
        int selectedRow = table.getSelectedRow();
        int row = selectedRow < 0 ? -1 : table.convertRowIndexToModel(selectedRow);
        int column = selectedMealColumn();
        // Removal targets the clicked cell; the dropdown remains available for assignment.
        MealType type = deleting && column > 0 ? MealType.values()[column - 1]
                : (MealType) mealType.getSelectedItem();
        Recipe recipe = (Recipe) recipes.getSelectedItem();
        if (row < 0 || type == null || (!deleting && recipe == null)) {
            JOptionPane.showMessageDialog(this, "Select a day, meal type and recipe (for assignment).");
            return;
        }
        LocalDate date = monday.plusDays(row);
        String id = monday.toString();
        runTask(() -> {
            if (deleting) controller.removeRecipe(id, date, type);
            else controller.addRecipe(id, recipe.getId(), date, type, Math.max(1, recipe.getServings()));
            return controller.getPlan(id);
        });
    }

    private int selectedMealColumn() {
        int column = table.getSelectedColumn();
        return column < 0 ? -1 : table.convertColumnIndexToModel(column);
    }

    private void syncMealTypeToSelection() {
        if (busy || table.getSelectedRow() < 0) return;
        int column = selectedMealColumn();
        if (column > 0) mealType.setSelectedItem(MealType.values()[column - 1]);
    }

    private void displayPlan(MealPlan plan) {
        resetRows();
        for (PlannedMeal meal : plan.getMeals()) {
            int row = (int) java.time.temporal.ChronoUnit.DAYS.between(monday, meal.getDate());
            if (row >= 0 && row < 7) {
                String title = meal.getRecipeTitle().isBlank()
                        ? titles.getOrDefault(meal.getRecipeId(), meal.getRecipeId()) : meal.getRecipeTitle();
                model.setValueAt(title + " (" + meal.getServings() + " servings)",
                        row, meal.getMealType().ordinal() + 1);
            }
        }
        loaded = true;
    }

    private void runTask(Callable<MealPlan> task) {
        busy = true;
        updateControls();
        new SwingWorker<MealPlan, Void>() {
            @Override protected MealPlan doInBackground() throws Exception { return task.call(); }
            @Override protected void done() {
                try {
                    displayPlan(get());
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                    JOptionPane.showMessageDialog(PlannerView.this, "Planner operation interrupted.");
                } catch (ExecutionException exception) {
                    JOptionPane.showMessageDialog(PlannerView.this,
                            "Planner operation failed: " + exception.getCause().getMessage());
                } finally {
                    busy = false;
                    updateControls();
                }
            }
        }.execute();
    }

    private void updateControls() {
        boolean connected = controller != null && !busy;
        previous.setEnabled(connected); next.setEnabled(connected);
        assign.setEnabled(connected && loaded); remove.setEnabled(connected && loaded);
        pdf.setEnabled(connected && loaded); ics.setEnabled(connected && loaded);
    }
}

package view;

import entity.MealType;
import entity.Recipe;
import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.function.Consumer;

/** One week, one row per day, three meal columns. Preview selections are local UI state. */
public final class PlannerView extends JPanel {
    private final LocalDate monday = LocalDate.now().with(DayOfWeek.MONDAY);
    private final DefaultTableModel model = new DefaultTableModel(new Object[]{"Day", "Breakfast", "Lunch", "Dinner"}, 0) {
        @Override public boolean isCellEditable(int r, int c) { return false; }
    };
    private final JTable table = new JTable(model);
    private final JComboBox<Recipe> recipes = new JComboBox<>(DemoData.RECIPES.toArray(new Recipe[0]));
    private final JComboBox<MealType> mealType = new JComboBox<>(MealType.values());

    public PlannerView(Consumer<String> onExport) {
        setLayout(new BorderLayout(12, 12));
        setBorder(BorderFactory.createEmptyBorder(18, 18, 18, 18));
        add(new JLabel("Weekly meal planner — Breakfast / Lunch / Dinner"), BorderLayout.NORTH);
        for (int day = 0; day < 7; day++) {
            LocalDate date = monday.plusDays(day);
            model.addRow(new Object[]{date.format(DateTimeFormatter.ofPattern("EEE, MMM d")), "", "", ""});
        }
        table.setRowHeight(58); table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        add(new JScrollPane(table), BorderLayout.CENTER);
        JPanel bottom = new JPanel(new BorderLayout());
        JPanel add = new JPanel(new FlowLayout(FlowLayout.LEFT));
        add.add(new JLabel("Recipe")); add.add(recipes); add.add(new JLabel("Meal")); add.add(mealType);
        JButton assign = new JButton("Assign to selected day");
        assign.addActionListener(e -> {
            int row = table.getSelectedRow();
            if (row < 0) { JOptionPane.showMessageDialog(this, "Select a day first."); return; }
            Recipe recipe = (Recipe) recipes.getSelectedItem();
            MealType type = (MealType) mealType.getSelectedItem();
            if (recipe != null && type != null) model.setValueAt(recipe.getTitle(), row, type.ordinal() + 1);
        });
        add.add(assign); bottom.add(add, BorderLayout.NORTH);
        JPanel export = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        JButton pdf = new JButton("Export calendar PDF");
        pdf.addActionListener(e -> onExport.accept("Calendar PDF"));
        JButton ics = new JButton("Export calendar .ics");
        ics.addActionListener(e -> onExport.accept("Calendar .ics"));
        export.add(pdf); export.add(ics); bottom.add(export, BorderLayout.SOUTH);
        add(bottom, BorderLayout.SOUTH);
    }
    public void selectRecipe(Recipe recipe) {
        for (int index = 0; index < recipes.getItemCount(); index++) {
            if (recipes.getItemAt(index).getId().equals(recipe.getId())) {
                recipes.setSelectedIndex(index);
                return;
            }
        }
        // Real UC1/UC2 results are not part of the original sample dropdown.
        recipes.addItem(recipe);
        recipes.setSelectedItem(recipe);
    }
    public LocalDate getWeekStart() { return monday; }
}

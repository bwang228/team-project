package view;

import entity.Recipe;
import javax.swing.*;
import java.awt.*;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/** UI composition root. Replace preview callbacks with controllers when each UC is implemented. */
public final class AppFrame extends JFrame {
    private final JTabbedPane tabs = new JTabbedPane();
    private final ResultsView results;
    private final DetailsView details;
    private final PlannerView planner;
    private List<String> pantry = List.of();

    public AppFrame() {
        super("Smart Recipe Finder — CSC207 Preview");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(1000, 670); setMinimumSize(new Dimension(760, 520));
        setLocationRelativeTo(null);
        UIManager.put("TabbedPane.selected", new Color(227, 241, 234));
        SearchView search = new SearchView(this::previewSearch);
        results = new ResultsView(this::showDetails, this::selectForPlanner);
        details = new DetailsView(this::pendingExport, this::selectForPlanner);
        planner = new PlannerView(this::pendingExport);
        tabs.addTab("Search", search);
        tabs.addTab("Results", results);
        tabs.addTab("Recipe details", details);
        tabs.addTab("Meal planner", planner);
        add(tabs);
        results.showRecipes(DemoData.RECIPES, pantry);
    }
    private void previewSearch(SearchView view) {
        pantry = Arrays.stream(view.getPantryText().split(","))
            .map(String::trim).filter(s -> !s.isEmpty()).collect(Collectors.toList());
        results.showRecipes(DemoData.RECIPES, pantry);
        tabs.setSelectedComponent(results);
        JOptionPane.showMessageDialog(this, "Preview results only. UC1/UC2 search and filters are not implemented yet.");
    }
    private void showDetails(Recipe recipe) { details.showRecipe(recipe, pantry); tabs.setSelectedComponent(details); }
    private void selectForPlanner(Recipe recipe) { planner.selectRecipe(recipe); tabs.setSelectedComponent(planner); }
    private void pendingExport(String kind) {
        JOptionPane.showMessageDialog(this, kind + " is a UC4 implementation slot; no file was created.");
    }
}

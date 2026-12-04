package interface_adapter;

import java.beans.PropertyChangeListener;
import java.beans.PropertyChangeSupport;
import java.util.List;
import java.util.Objects;

/** UI-independent, immutable snapshots. Swing observers must marshal updates onto the EDT. */
public final class FilterViewModel {
    public enum Status { IDLE, LOADING, SUCCESS, ERROR }

    /** Display-ready row, shared by UC2's presenter and the existing results view. */
    public static final class Row {
        private final List<String> missingIngredients;
        private final String recipeId;
        private final String title;
        private final String dietaryTags;
        private final String calories;
        private final String protein;
        private final String carbs;
        private final String fat;
        private final Double caloriesValue;
        private final Double proteinValue;

        public Row(String recipeId, String title, String dietaryTags,
                   String calories, String protein, String carbs, String fat) {
            this(recipeId, title, dietaryTags, calories, protein, carbs, fat, null);
        }

        public Row(String recipeId, String title, String dietaryTags,
                   String calories, String protein, String carbs, String fat, List<String> missingIngredients) {
            this(recipeId, title, dietaryTags, calories, protein, carbs, fat, missingIngredients,
                numericValue(calories), numericValue(protein));
        }

        public Row(String recipeId, String title, String dietaryTags,
                   String calories, String protein, String carbs, String fat, List<String> missingIngredients,
                   Double caloriesValue, Double proteinValue) {
            this.missingIngredients = missingIngredients == null ? null : List.copyOf(missingIngredients);
            this.recipeId = Objects.requireNonNull(recipeId);
            this.title = Objects.requireNonNull(title);
            this.dietaryTags = Objects.requireNonNull(dietaryTags);
            this.calories = Objects.requireNonNull(calories);
            this.protein = Objects.requireNonNull(protein);
            this.carbs = Objects.requireNonNull(carbs);
            this.fat = Objects.requireNonNull(fat);
            this.caloriesValue = validNumber(caloriesValue);
            this.proteinValue = validNumber(proteinValue);
        }
        public List<String> getMissingIngredients() { return missingIngredients; }
        public String getRecipeId() { return recipeId; }
        public String getTitle() { return title; }
        public String getDietaryTags() { return dietaryTags; }
        public String getCalories() { return calories; }
        public String getProtein() { return protein; }
        public String getCarbs() { return carbs; }
        public String getFat() { return fat; }
        public Double getCaloriesValue() { return caloriesValue; }
        public Double getProteinValue() { return proteinValue; }

        private static Double numericValue(String value) {
            try { return validNumber(Double.valueOf(value)); }
            catch (NumberFormatException | NullPointerException exception) { return null; }
        }

        private static Double validNumber(Double value) {
            return value != null && Double.isFinite(value) && value >= 0 ? value : null;
        }
    }

    public static final class State {
        private final Status status;
        private final List<Row> rows;
        private final String message;

        private State(Status status, List<Row> rows, String message) {
            this.status = status;
            this.rows = List.copyOf(rows);
            this.message = message;
        }
        public Status getStatus() { return status; }
        public List<Row> getRows() { return rows; }
        public String getMessage() { return message; }
    }

    private final PropertyChangeSupport changes = new PropertyChangeSupport(this);
    private volatile State state = new State(Status.IDLE, List.of(),
        "Choose dietary restrictions, nutritional limits, or both.");

    public State getState() { return state; }

    public void startSearch() { setState(new State(Status.LOADING, List.of(), "Filtering recipes...")); }

    public void showResults(List<Row> rows, String message) {
        setState(new State(Status.SUCCESS, rows, message));
    }

    public void showError(String message) {
        setState(new State(Status.ERROR, List.of(), message));
    }

    public void addPropertyChangeListener(PropertyChangeListener listener) {
        changes.addPropertyChangeListener("state", listener);
    }

    private void setState(State next) {
        State previous = state;
        state = next;
        changes.firePropertyChange("state", previous, next);
    }
}

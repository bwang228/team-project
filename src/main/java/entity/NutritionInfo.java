package entity;

/** All values are per serving. Null Recipe.nutrition means unknown, not zero. */
public final class NutritionInfo {
    private final double calories;
    private final double proteinGrams;
    private final double carbsGrams;
    private final double fatGrams;

    public NutritionInfo(double calories, double proteinGrams, double carbsGrams, double fatGrams) {
        this.calories = calories;
        this.proteinGrams = proteinGrams;
        this.carbsGrams = carbsGrams;
        this.fatGrams = fatGrams;
    }

    public double getCalories() { return calories; }
    public double getProteinGrams() { return proteinGrams; }
    public double getCarbsGrams() { return carbsGrams; }
    public double getFatGrams() { return fatGrams; }
}

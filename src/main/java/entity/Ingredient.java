package entity;

import java.util.Objects;

/** Recipe-wide quantity (not per serving); NaN means an unavailable amount. Unit may be empty.
 * Quantity and unit are descriptive until conversion rules are agreed.
 */
public final class Ingredient {
    private final String name;
    private final double quantity;
    private final String unit;

    public Ingredient(String name, double quantity, String unit) {
        this.name = Objects.requireNonNull(name);
        this.quantity = quantity;
        this.unit = Objects.requireNonNull(unit);
    }

    public String getName() { return name; }
    public double getQuantity() { return quantity; }
    public String getUnit() { return unit; }

    @Override public String toString() { return quantity + " " + unit + " " + name; }
}

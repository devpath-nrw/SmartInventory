package org.example;

public enum ProductCategory {
    AUTOMATION("Automatisierung"),
    SENSORS("Sensorik"),
    ELECTRICAL_COMPONENTS("Elektrokomponenten"),
    MECHANICAL_COMPONENTS("Mechanik"),
    PNEUMATICS("Pneumatik"),
    OTHER("Sonstiges");

    private final String label;

    ProductCategory(String label) {
        this.label = label;
    }

    @Override
    public String toString() {
        return label;
    }
}

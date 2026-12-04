package org.example;

enum StockStatus {
    AVAILABLE("Verfügbar", "status-available"),
    LOW_STOCK("Niedriger Bestand", "status-low"),
    OUT_OF_STOCK("Nicht auf Lager", "status-out");

    private final String label;
    private final String style;

    StockStatus(String label, String style) {
        this.label = label;
        this.style = style;
    }

    static StockStatus of(int current, int minimum) {
        if (current == 0) {
            return OUT_OF_STOCK;
        }
        return current <= minimum ? LOW_STOCK : AVAILABLE;
    }

    String style() {
        return style;
    }

    @Override
    public String toString() {
        return label;
    }
}

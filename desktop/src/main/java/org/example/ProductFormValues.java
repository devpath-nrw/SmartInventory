package org.example;

import java.math.BigDecimal;

final class ProductFormValues {
    private static final BigDecimal MAX_PRICE = new BigDecimal("99999999.99");

    private ProductFormValues() {
    }

    static InventoryProduct parse(String idText, String nameText, String priceText, String quantityText) {
        return parse(idText, nameText, priceText, quantityText, ProductCategory.OTHER, "0");
    }

    static InventoryProduct parse(String idText, String nameText, String priceText, String quantityText,
                                  ProductCategory category, String minimumText) {
        int id;
        int quantity;
        BigDecimal price;
        try {
            id = Integer.parseInt(idText.strip());
            quantity = Integer.parseInt(quantityText.strip());
            price = new BigDecimal(priceText.strip().replace(',', '.'));
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException("Bitte gültige Zahlen für Produkt-ID, Preis und Bestand eingeben.");
        }
        if (id <= 0) {
            throw new IllegalArgumentException("Die Produkt-ID muss größer als null sein.");
        }
        String name = nameText.strip();
        if (name.isBlank() || name.length() > 100) {
            throw new IllegalArgumentException("Der Produktname muss 1 bis 100 Zeichen enthalten.");
        }
        if (price.signum() < 0 || price.compareTo(MAX_PRICE) > 0 || price.scale() > 2) {
            throw new IllegalArgumentException("Der Preis muss zwischen 0,00 € und 99.999.999,99 € liegen und darf höchstens zwei Nachkommastellen haben.");
        }
        if (quantity < 0) {
            throw new IllegalArgumentException("Der Lagerbestand darf nicht negativ sein.");
        }
        int minimum;
        try {
            minimum = Integer.parseInt(minimumText.strip());
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException("Bitte eine ganze Zahl für den Mindestbestand eingeben.");
        }
        if (minimum < 0) {
            throw new IllegalArgumentException("Der Mindestbestand darf nicht negativ sein.");
        }
        if (category == null) {
            throw new IllegalArgumentException("Bitte eine Kategorie auswählen.");
        }
        return new InventoryProduct(id, name, price.setScale(2), quantity, category, minimum);
    }
}

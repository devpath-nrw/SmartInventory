package org.example;

import java.math.BigDecimal;
import java.util.Scanner;
import java.util.concurrent.CompletionException;

public class Main {
    public static void main(String[] args) {
        InventoryClient client;
        try {
            client = InventoryClient.configured();
        } catch (IllegalArgumentException exception) {
            System.out.println(exception.getMessage());
            return;
        }

        try (Scanner scanner = new Scanner(System.in)) {
            while (true) {
                System.out.println("""

                        ===== SMART INVENTORY =====
                        1. Produkt hinzufügen
                        2. Alle Produkte anzeigen
                        3. Produkt suchen
                        4. Produkt löschen
                        5. Produkt bearbeiten
                        0. Programm beenden""");
                System.out.print("Deine Auswahl: ");

                if (!scanner.hasNextLine()) {
                    return;
                }
                try {
                    switch (scanner.nextLine()) {
                        case "1" -> {
                            int id = readInt(scanner, "Produkt-ID: ");
                            String name = read(scanner, "Produktname: ");
                            BigDecimal price = readPrice(scanner, "Preis: ");
                            int quantity = readInt(scanner, "Menge: ");
                            InventoryProduct saved = client.create(new InventoryProduct(id, name, price, quantity)).join();
                            System.out.println("Produkt gespeichert: " + saved.name());
                        }
                        case "2" -> {
                            var products = client.list().join();
                            if (products.isEmpty()) {
                                System.out.println("Lager ist leer.");
                            }
                            products.forEach(Main::display);
                        }
                        case "3" -> display(client.get(readInt(scanner, "Gesuchte Produkt-ID: ")).join());
                        case "4" -> {
                            client.delete(readInt(scanner, "Produkt-ID zum Löschen: ")).join();
                            System.out.println("Produkt gelöscht.");
                        }
                        case "5" -> {
                            int id = readInt(scanner, "Produkt-ID: ");
                            BigDecimal price = readPrice(scanner, "Neuer Preis: ");
                            int quantity = readInt(scanner, "Neue Menge: ");
                            InventoryProduct existing = client.get(id).join();
                            client.update(new InventoryProduct(id, existing.name(), price, quantity,
                                    existing.category(), existing.minimumStock())).join();
                            System.out.println("Produkt erfolgreich aktualisiert!");
                        }
                        case "0" -> {
                            System.out.println("Programm beendet.");
                            return;
                        }
                        default -> System.out.println("Ungültige Auswahl!");
                    }
                } catch (NumberFormatException exception) {
                    System.out.println("Bitte gültige Zahlen eingeben!");
                } catch (CompletionException exception) {
                    System.out.println(InventoryRequestException.message(exception));
                } catch (java.util.NoSuchElementException exception) {
                    return;
                }
            }
        }
    }

    private static String read(Scanner scanner, String prompt) {
        System.out.print(prompt);
        return scanner.nextLine().trim();
    }

    private static int readInt(Scanner scanner, String prompt) {
        return Integer.parseInt(read(scanner, prompt));
    }

    private static BigDecimal readPrice(Scanner scanner, String prompt) {
        return new BigDecimal(read(scanner, prompt).replace(',', '.'));
    }

    private static void display(InventoryProduct product) {
        System.out.println("ID: " + product.id());
        System.out.println("Name: " + product.name());
        System.out.println("Preis: " + product.price().toPlainString() + " EUR");
        System.out.println("Bestand: " + product.quantity());
        System.out.println("Kategorie: " + product.category());
        System.out.println("Mindestbestand: " + product.minimumStock());
        System.out.println("Status: " + product.stockStatus());
        System.out.println("--------------------");
    }
}

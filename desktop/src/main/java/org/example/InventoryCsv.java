package org.example;

import java.io.IOException;
import java.io.Writer;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;

final class InventoryCsv {
    private InventoryCsv() {
    }

    static void export(Path destination, List<InventoryProduct> products) throws IOException {
        Path file = destination.toAbsolutePath();
        Path temporary = Files.createTempFile(file.getParent(), ".smartinventory-", ".csv");
        try {
            try (Writer writer = Files.newBufferedWriter(temporary, StandardCharsets.UTF_8)) {
                write(writer, products);
            }
            try {
                Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException exception) {
                Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    static void write(Writer writer, List<InventoryProduct> products) throws IOException {
        writer.write("\uFEFFProdukt-ID;Produktname;Kategorie;Einzelpreis (EUR);Bestand;Mindestbestand;Status;Lagerwert (EUR)\r\n");
        for (InventoryProduct product : products) {
            writer.write(String.join(";", Integer.toString(product.id()), text(product.name()),
                    text(product.category().toString()), decimal(product.price()), Integer.toString(product.quantity()),
                    product.minimumStock().toString(), text(product.stockStatus().toString()),
                    decimal(InventoryMetrics.stockValue(product))) + "\r\n");
        }
    }

    private static String decimal(BigDecimal value) {
        return value.setScale(2, RoundingMode.UNNECESSARY).toPlainString().replace('.', ',');
    }

    private static String text(String value) {
        int index = 0;
        boolean formula = false;
        while (index < value.length()) {
            int character = value.codePointAt(index);
            if (character == '\t' || character == '\n' || character == '\r' || "=+-@＝＋－＠".indexOf(character) >= 0) {
                formula = true;
                break;
            }
            if (!(Character.isWhitespace(character) || Character.isSpaceChar(character)
                    || Character.isISOControl(character) || Character.getType(character) == Character.FORMAT)) {
                break;
            }
            index += Character.charCount(character);
        }
        return "\"" + (formula ? "'" : "") + value.replace("\"", "\"\"") + "\"";
    }
}

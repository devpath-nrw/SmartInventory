package org.example;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.StringWriter;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class InventoryCsvTest {
    @TempDir
    Path folder;

    @Test
    void writesGermanExcelDialectAndEscapesQuotesSeparatorsAndNewlines() throws Exception {
        Path csv = folder.resolve("Lager.csv");
        Files.writeString(csv, "vorheriger Inhalt");
        InventoryCsv.export(csv, List.of(product("Öl; \"Pro\"\nSensor")));
        byte[] file = Files.readAllBytes(csv);
        assertArrayEquals(new byte[]{(byte) 0xef, (byte) 0xbb, (byte) 0xbf}, java.util.Arrays.copyOf(file, 3));
        String contents = new String(file, StandardCharsets.UTF_8);
        assertTrue(contents.startsWith("\uFEFFProdukt-ID;Produktname;Kategorie;"));
        assertTrue(contents.endsWith("42;\"Öl; \"\"Pro\"\"\nSensor\";\"Sensorik\";0,29;3;4;\"Niedriger Bestand\";0,87\r\n"));
        try (var files = Files.list(folder)) {
            assertEquals(1, files.count());
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"=2+3", " +1", "   -10", "@A1", "\tNAME", "\rNAME", "＝2+3", "\uFEFF@A1"})
    void writesFormulaLikeNamesAsText(String name) throws Exception {
        var writer = new StringWriter();
        InventoryCsv.write(writer, List.of(product(name)));
        assertTrue(writer.toString().contains("42;\"'" + name + "\";"));
    }

    private static InventoryProduct product(String name) {
        return new InventoryProduct(42, name, new BigDecimal("0.29"), 3, ProductCategory.SENSORS, 4);
    }
}

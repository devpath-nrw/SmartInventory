package org.example;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProductFormValuesTest {
    @Test
    void acceptsGermanDecimalAndKeepsExactCents() {
        var product = ProductFormValues.parse(" 101 ", "  Prüfsensor  ", "99999999,99", "0");
        assertEquals(new InventoryProduct(101, "Prüfsensor", new BigDecimal("99999999.99"), 0), product);
        assertEquals(new BigDecimal("0.10"), ProductFormValues.parse("1", "Sensor", "0.1", "3").price());
    }

    @ParameterizedTest
    @CsvSource({
            "0,Sensor,1.20,1,Produkt-ID",
            "1,'   ',1.20,1,Produktname",
            "1,Sensor,-1,1,Preis",
            "1,Sensor,0.001,1,Preis",
            "1,Sensor,100000000,1,Preis",
            "1,Sensor,1.20,-1,Lagerbestand",
            "1,Sensor,1.20,1.5,gültige Zahlen"
    })
    void rejectsInvalidInputsWithGermanFeedback(String id, String name, String price, String quantity, String hint) {
        var error = assertThrows(IllegalArgumentException.class,
                () -> ProductFormValues.parse(id, name, price, quantity));
        assertTrue(error.getMessage().contains(hint));
    }

    @Test
    void rejectsNamesLongerThanTheDatabaseColumn() {
        assertThrows(IllegalArgumentException.class,
                () -> ProductFormValues.parse("1", "X".repeat(101), "2.40", "1"));
    }
}

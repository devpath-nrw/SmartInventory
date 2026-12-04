package org.example;

import java.net.http.HttpTimeoutException;
import java.util.concurrent.CompletionException;

final class InventoryRequestException extends RuntimeException {
    private final int statusCode;

    InventoryRequestException(int statusCode, String message) {
        super(message);
        this.statusCode = statusCode;
    }

    int statusCode() {
        return statusCode;
    }

    static InventoryRequestException forStatus(int status) {
        String message = switch (status) {
            case 400, 422 -> "Ungültige Produktdaten. Bitte ID, Name, Preis und Bestand prüfen.";
            case 404 -> "Produkt wurde nicht gefunden.";
            case 409 -> "Diese Produkt-ID existiert bereits.";
            case 503 -> "Der Inventarserver ist vorübergehend nicht verfügbar.";
            default -> "Der Inventarserver konnte die Anfrage nicht verarbeiten (HTTP " + status + ").";
        };
        return new InventoryRequestException(status, message);
    }

    static InventoryRequestException connectionFailure(Throwable error) {
        Throwable cause = unwrap(error);
        if (cause instanceof HttpTimeoutException || cause instanceof java.util.concurrent.TimeoutException) {
            return new InventoryRequestException(0, "Zeitüberschreitung. Bitte den Inventarbestand aktualisieren.");
        }
        return new InventoryRequestException(0, "Der Inventarserver ist nicht erreichbar. Bitte die Verbindung prüfen.");
    }

    static String message(Throwable error) {
        Throwable cause = unwrap(error);
        return cause instanceof InventoryRequestException ? cause.getMessage()
                : "Die Inventaranfrage konnte nicht abgeschlossen werden.";
    }

    private static Throwable unwrap(Throwable error) {
        while (error instanceof CompletionException && error.getCause() != null) {
            error = error.getCause();
        }
        return error;
    }
}

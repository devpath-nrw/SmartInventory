package org.example;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import tools.jackson.databind.cfg.EnumFeature;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

class ProductApiClientTest {
    private static final String PRODUCTS = "/api/v1/products";
    private static final String PRODUCT_JSON = """
            {"id":12,"name":"Münchner Monitor","price":99999999.99,"quantity":2}
            """;
    private final JsonMapper json = JsonMapper.builder().disable(EnumFeature.READ_ENUMS_USING_TO_STRING).build();
    private HttpServer server;

    @BeforeEach
    void startServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.start();
    }

    @AfterEach
    void stopServer() {
        server.stop(0);
    }

    @Test
    void sendsCrudRequestsAndPreservesExactJsonPrices() {
        var requests = new ConcurrentLinkedQueue<RecordedRequest>();
        server.createContext("/inventory" + PRODUCTS, exchange -> {
            try (exchange) {
                String method = exchange.getRequestMethod();
                String path = exchange.getRequestURI().getPath();
                requests.add(new RecordedRequest(method, path,
                        new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8),
                        exchange.getRequestHeaders().getFirst("Content-Type")));
                switch (method) {
                    case "POST" -> respond(exchange, 201, PRODUCT_JSON);
                    case "PUT" -> respond(exchange, 200, PRODUCT_JSON.replace("99999999.99", "0.10"));
                    case "DELETE" -> exchange.sendResponseHeaders(204, -1);
                    default -> respond(exchange, 200, path.endsWith("/12") ? PRODUCT_JSON : "[" + PRODUCT_JSON + "]");
                }
            }
        });

        var client = new ProductApiClient(baseUrl() + "/inventory/");
        var product = new InventoryProduct(12, "Münchner Monitor", new BigDecimal("99999999.99"), 2);
        var updated = new InventoryProduct(12, product.name(), new BigDecimal("0.10"), 2);
        assertEquals(List.of(product), client.list().join());
        assertEquals(product, client.get(12).join());
        assertEquals(product, client.create(product).join());
        assertEquals(updated, client.update(updated).join());
        client.delete(12).join();

        var sent = List.copyOf(requests);
        String collection = "/inventory" + PRODUCTS;
        assertEquals(List.of("GET " + collection, "GET " + collection + "/12", "POST " + collection,
                        "PUT " + collection + "/12", "DELETE " + collection + "/12"),
                sent.stream().map(request -> request.method() + " " + request.path()).toList());
        var update = json.readTree(sent.get(3).body());
        assertEquals("application/json", sent.get(2).contentType());
        assertEquals(product, json.readValue(sent.get(2).body(), InventoryProduct.class));
        assertFalse(update.has("id"));
        assertEquals(new UpdatedFields(product.name(), new BigDecimal("0.10"), 2, ProductCategory.OTHER, 0),
                json.readValue(sent.get(3).body(), UpdatedFields.class));
    }

    @Test
    void exchangesApiCategoryCodesRatherThanGermanDisplayLabels() {
        var sent = new ConcurrentLinkedQueue<String>();
        String response = """
                {"id":12,"name":"Drucksensor","price":0.29,"quantity":2,"category":"SENSORS","minimumStock":3}
                """;
        server.createContext(PRODUCTS, exchange -> {
            try (exchange) {
                sent.add(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
                respond(exchange, 200, response);
            }
        });
        var client = new ProductApiClient(baseUrl());
        var product = client.get(12).join();
        assertEquals(ProductCategory.SENSORS, product.category());
        assertEquals(3, product.minimumStock());
        assertEquals(product, client.update(product).join());
        var update = json.readTree(List.copyOf(sent).getLast());
        assertEquals("SENSORS", update.get("category").asString());
        assertEquals(3, update.get("minimumStock").asInt());
    }

    @ParameterizedTest
    @CsvSource({
            "400, Ungültige Produktdaten",
            "404, Produkt wurde nicht gefunden",
            "409, Diese Produkt-ID existiert bereits",
            "503, Der Inventarserver ist vorübergehend nicht verfügbar"
    })
    void mapsHttpErrorsToGermanWithoutShowingServerDetails(int status, String text) {
        server.createContext(PRODUCTS, exchange -> {
            try (exchange) {
                respond(exchange, status, "{\"detail\":\"Internal server detail\"}");
            }
        });

        var failure = assertThrows(CompletionException.class, () -> new ProductApiClient(baseUrl()).get(12).join());
        var error = assertInstanceOf(InventoryRequestException.class, failure.getCause());
        assertEquals(status, error.statusCode());
        assertTrue(InventoryRequestException.message(failure).startsWith(text));
        assertFalse(InventoryRequestException.message(failure).contains("Internal server detail"));
    }

    @Test
    void mapsConnectionFailure() {
        var client = new ProductApiClient(baseUrl());
        server.stop(0);
        var failure = assertThrows(CompletionException.class, () -> client.list().join());
        assertTrue(InventoryRequestException.message(failure).contains("nicht erreichbar"));
    }

    @Test
    void returnsBeforeReceivingResponseAndTimesOutOnIncompleteBody() throws Exception {
        var sentHeaders = new CountDownLatch(1);
        var finishResponse = new CountDownLatch(1);
        server.createContext(PRODUCTS, exchange -> {
            try (exchange) {
                exchange.sendResponseHeaders(200, 2);
                exchange.getResponseBody().write('[');
                exchange.getResponseBody().flush();
                sentHeaders.countDown();
                finishResponse.await(5, TimeUnit.SECONDS);
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
            }
        });

        try {
            var request = new ProductApiClient(baseUrl(), Duration.ofSeconds(2)).list();
            assertTrue(sentHeaders.await(5, TimeUnit.SECONDS));
            assertFalse(request.isDone());
            var failure = assertThrows(CompletionException.class, request::join);
            assertTrue(InventoryRequestException.message(failure).startsWith("Zeitüberschreitung"));
        } finally {
            finishResponse.countDown();
        }
    }

    @Test
    void reportsMalformedSuccessResponseInGerman() {
        server.createContext(PRODUCTS, exchange -> {
            try (exchange) {
                respond(exchange, 200, "not JSON");
            }
        });
        var failure = assertThrows(CompletionException.class, () -> new ProductApiClient(baseUrl()).list().join());
        assertTrue(InventoryRequestException.message(failure).contains("ungültige Produktdaten geliefert"));
    }

    private String baseUrl() {
        return "http://127.0.0.1:" + server.getAddress().getPort();
    }

    private static void respond(HttpExchange exchange, int status, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json");
        exchange.sendResponseHeaders(status, bytes.length);
        exchange.getResponseBody().write(bytes);
    }

    private record RecordedRequest(String method, String path, String body, String contentType) {
    }

    private record UpdatedFields(String name, BigDecimal price, int quantity, ProductCategory category, int minimumStock) {
    }
}

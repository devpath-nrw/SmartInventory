package org.example;

import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.cfg.EnumFeature;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;

public final class ProductApiClient implements InventoryClient {
    private static final Duration DEFAULT_TIMEOUT = Duration.ofSeconds(8);
    private static final TypeReference<List<InventoryProduct>> PRODUCT_LIST = new TypeReference<>() {};

    private final URI productsUri;
    private final Duration timeout;
    private final HttpClient http;
    private final JsonMapper json = JsonMapper.builder()
            .disable(EnumFeature.READ_ENUMS_USING_TO_STRING, EnumFeature.WRITE_ENUMS_USING_TO_STRING)
            .build();

    public ProductApiClient(String baseUrl) {
        this(baseUrl, DEFAULT_TIMEOUT);
    }

    ProductApiClient(String baseUrl, Duration timeout) {
        URI base;
        try {
            base = URI.create(baseUrl.strip());
        } catch (IllegalArgumentException exception) {
            throw invalidBaseUrl();
        }
        if (!("http".equalsIgnoreCase(base.getScheme()) || "https".equalsIgnoreCase(base.getScheme()))
                || base.getHost() == null || base.getRawQuery() != null || base.getRawFragment() != null
                || base.getRawUserInfo() != null) {
            throw invalidBaseUrl();
        }
        productsUri = URI.create(base.toString().replaceFirst("/+$", "") + "/api/v1/products");
        this.timeout = timeout;
        http = HttpClient.newBuilder().connectTimeout(timeout).build();
    }

    private static IllegalArgumentException invalidBaseUrl() {
        return new IllegalArgumentException("Die konfigurierte API-Adresse ist ungültig.");
    }

    @Override
    public CompletableFuture<List<InventoryProduct>> list() {
        return send(request(productsUri).GET().build(), 200, body -> List.copyOf(json.readValue(body, PRODUCT_LIST)));
    }

    @Override
    public CompletableFuture<InventoryProduct> get(int id) {
        return send(request(productUri(id)).GET().build(), 200, this::readProduct);
    }

    @Override
    public CompletableFuture<InventoryProduct> create(InventoryProduct product) {
        return write(productsUri, "POST", product, 201);
    }

    @Override
    public CompletableFuture<InventoryProduct> update(InventoryProduct product) {
        return write(productUri(product.id()), "PUT",
                new UpdateBody(product.name(), product.price(), product.quantity(),
                        product.category(), product.minimumStock()), 200);
    }

    @Override
    public CompletableFuture<Void> delete(int id) {
        return send(request(productUri(id)).DELETE().build(), 204, body -> null);
    }

    private URI productUri(int id) {
        return URI.create(productsUri + "/" + id);
    }

    private HttpRequest.Builder request(URI uri) {
        return HttpRequest.newBuilder(uri).timeout(timeout)
                .header("Accept", "application/json, application/problem+json");
    }

    private CompletableFuture<InventoryProduct> write(URI uri, String method, Object body, int status) {
        return CompletableFuture.supplyAsync(() -> json.writeValueAsString(body))
                .thenCompose(payload -> send(request(uri).header("Content-Type", "application/json")
                        .method(method, HttpRequest.BodyPublishers.ofString(payload)).build(), status, this::readProduct));
    }

    private InventoryProduct readProduct(String body) {
        return Objects.requireNonNull(json.readValue(body, InventoryProduct.class));
    }

    private <T> CompletableFuture<T> send(HttpRequest request, int expectedStatus, Function<String, T> decode) {
        CompletableFuture<HttpResponse<String>> response = http.sendAsync(request, HttpResponse.BodyHandlers.ofString());
        return response.copy().orTimeout(timeout.toMillis(), TimeUnit.MILLISECONDS)
                .handleAsync((received, error) -> {
                    if (error != null) {
                        response.cancel(true);
                        throw InventoryRequestException.connectionFailure(error);
                    }
                    if (received.statusCode() != expectedStatus) {
                        throw InventoryRequestException.forStatus(received.statusCode());
                    }
                    try {
                        return decode.apply(received.body());
                    } catch (JacksonException | NullPointerException exception) {
                        throw new InventoryRequestException(0, "Der Inventarserver hat ungültige Produktdaten geliefert.");
                    }
                });
    }

    private record UpdateBody(String name, BigDecimal price, int quantity, ProductCategory category, int minimumStock) {
    }
}

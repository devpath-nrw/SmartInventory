package org.example.inventory.product;

final class ProductNotFoundException extends RuntimeException {
    ProductNotFoundException(int id) {
        super("Product " + id + " was not found.");
    }
}

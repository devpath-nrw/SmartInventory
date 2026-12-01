package org.example.inventory.product;

final class DuplicateProductException extends RuntimeException {
    DuplicateProductException(int id, Throwable cause) {
        super("Product " + id + " already exists.", cause);
    }
}

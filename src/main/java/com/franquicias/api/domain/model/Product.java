package com.franquicias.api.domain.model;

import com.franquicias.api.domain.exception.InvalidDataException;

public record Product(String id, String name, int stock) {

    public Product {
        if (name == null || name.isBlank()) {
            throw new InvalidDataException("Product name is required");
        }
        if (stock < 0) {
            throw new InvalidDataException("Stock cannot be negative");
        }
        name = name.trim();
    }

    public Product withName(String newName) {
        return new Product(id, newName, stock);
    }

    public Product withStock(int newStock) {
        return new Product(id, name, newStock);
    }
}

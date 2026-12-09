package com.franquicias.api.domain.model;

import com.franquicias.api.domain.exception.DuplicateResourceException;
import com.franquicias.api.domain.exception.InvalidDataException;
import com.franquicias.api.domain.exception.ResourceNotFoundException;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.function.UnaryOperator;

public record Branch(String id, String name, List<Product> products) {

    public Branch {
        if (name == null || name.isBlank()) {
            throw new InvalidDataException("Branch name is required");
        }
        name = name.trim();
        products = products == null ? List.of() : List.copyOf(products);
    }

    public static Branch create(String id, String name) {
        return new Branch(id, name, List.of());
    }

    public Branch withName(String newName) {
        return new Branch(id, newName, products);
    }

    public Branch addProduct(Product product) {
        ensureProductNameIsAvailable(product.name(), null);
        List<Product> updated = new ArrayList<>(products);
        updated.add(product);
        return new Branch(id, name, updated);
    }

    public Branch removeProduct(String productId) {
        findProduct(productId);
        return new Branch(id, name, products.stream()
                .filter(p -> !p.id().equals(productId))
                .toList());
    }

    public Branch updateProduct(String productId, UnaryOperator<Product> change) {
        Product updatedProduct = change.apply(findProduct(productId));
        ensureProductNameIsAvailable(updatedProduct.name(), productId);
        return new Branch(id, name, products.stream()
                .map(p -> p.id().equals(productId) ? updatedProduct : p)
                .toList());
    }

    public Product findProduct(String productId) {
        return products.stream()
                .filter(p -> p.id().equals(productId))
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Product", productId));
    }

    /**
     * Producto con mayor stock. En caso de empate se toma el primero en orden alfabetico
     * para que la respuesta sea siempre la misma.
     */
    public Optional<Product> productWithMostStock() {
        return products.stream()
                .max(Comparator.comparingInt(Product::stock)
                        .thenComparing(Product::name, Comparator.reverseOrder()));
    }

    private void ensureProductNameIsAvailable(String productName, String excludedId) {
        boolean taken = products.stream()
                .filter(p -> !p.id().equals(excludedId))
                .anyMatch(p -> p.name().equalsIgnoreCase(productName));
        if (taken) {
            throw new DuplicateResourceException(
                    "A product named '%s' already exists in branch '%s'".formatted(productName, name));
        }
    }
}

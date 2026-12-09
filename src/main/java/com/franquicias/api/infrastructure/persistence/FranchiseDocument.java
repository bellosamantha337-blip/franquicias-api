package com.franquicias.api.infrastructure.persistence;

import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Version;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.util.List;

@Document(collection = "franchises")
public record FranchiseDocument(
        @Id String id,
        @Indexed(unique = true) String name,
        List<BranchDocument> branches,
        @Version Long version) {

    public record BranchDocument(String id, String name, List<ProductDocument> products) {
    }

    public record ProductDocument(String id, String name, int stock) {
    }
}

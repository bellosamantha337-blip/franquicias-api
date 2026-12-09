package com.franquicias.api.infrastructure.persistence;

import com.franquicias.api.domain.model.Branch;
import com.franquicias.api.domain.model.Franchise;
import com.franquicias.api.domain.model.Product;
import com.franquicias.api.infrastructure.persistence.FranchiseDocument.BranchDocument;
import com.franquicias.api.infrastructure.persistence.FranchiseDocument.ProductDocument;

import java.util.List;

final class FranchiseDocumentMapper {

    private FranchiseDocumentMapper() {
    }

    static FranchiseDocument toDocument(Franchise franchise) {
        List<BranchDocument> branches = franchise.branches().stream()
                .map(FranchiseDocumentMapper::branchToDocument)
                .toList();
        return new FranchiseDocument(franchise.id(), franchise.name(), branches, franchise.version());
    }

    static Franchise toDomain(FranchiseDocument document) {
        List<Branch> branches = nullSafe(document.branches()).stream()
                .map(FranchiseDocumentMapper::branchToDomain)
                .toList();
        return new Franchise(document.id(), document.name(), branches, document.version());
    }

    private static BranchDocument branchToDocument(Branch branch) {
        List<ProductDocument> products = branch.products().stream()
                .map(p -> new ProductDocument(p.id(), p.name(), p.stock()))
                .toList();
        return new BranchDocument(branch.id(), branch.name(), products);
    }

    private static Branch branchToDomain(BranchDocument branch) {
        List<Product> products = nullSafe(branch.products()).stream()
                .map(p -> new Product(p.id(), p.name(), p.stock()))
                .toList();
        return new Branch(branch.id(), branch.name(), products);
    }

    private static <T> List<T> nullSafe(List<T> list) {
        return list == null ? List.of() : list;
    }
}

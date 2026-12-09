package com.franquicias.api.application;

import com.franquicias.api.domain.exception.ConcurrentUpdateException;
import com.franquicias.api.domain.exception.DuplicateResourceException;
import com.franquicias.api.domain.exception.ResourceNotFoundException;
import com.franquicias.api.domain.model.Branch;
import com.franquicias.api.domain.model.BranchTopProduct;
import com.franquicias.api.domain.model.Franchise;
import com.franquicias.api.domain.model.Product;
import com.franquicias.api.domain.port.FranchiseRepository;
import com.franquicias.api.domain.port.IdGenerator;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.util.retry.Retry;

import java.util.function.UnaryOperator;

public class FranchiseUseCase {

    private static final int MAX_CONCURRENT_RETRIES = 3;

    private final FranchiseRepository repository;
    private final IdGenerator idGenerator;

    public FranchiseUseCase(FranchiseRepository repository, IdGenerator idGenerator) {
        this.repository = repository;
        this.idGenerator = idGenerator;
    }

    public Mono<Franchise> createFranchise(String name) {
        return Mono.fromCallable(() -> Franchise.create(idGenerator.newId(), name))
                .flatMap(franchise -> ensureFranchiseNameIsAvailable(franchise.name())
                        .then(Mono.defer(() -> repository.save(franchise))));
    }

    public Mono<Franchise> getFranchise(String franchiseId) {
        return findFranchise(franchiseId);
    }

    public Flux<Franchise> getAllFranchises() {
        return repository.findAll();
    }

    public Mono<Franchise> updateFranchiseName(String franchiseId, String newName) {
        return findFranchise(franchiseId)
                .flatMap(current -> {
                    Franchise renamed = current.withName(newName);
                    Mono<Void> check = renamed.name().equalsIgnoreCase(current.name())
                            ? Mono.empty()
                            : ensureFranchiseNameIsAvailable(renamed.name());
                    return check.then(Mono.defer(() -> repository.save(renamed)));
                });
    }

    public Mono<Branch> addBranch(String franchiseId, String branchName) {
        String branchId = idGenerator.newId();
        return modifyFranchise(franchiseId, franchise -> franchise.addBranch(Branch.create(branchId, branchName)))
                .map(franchise -> franchise.findBranch(branchId));
    }

    public Mono<Branch> updateBranchName(String franchiseId, String branchId, String newName) {
        return modifyFranchise(franchiseId, franchise -> franchise.updateBranch(branchId, b -> b.withName(newName)))
                .map(franchise -> franchise.findBranch(branchId));
    }

    public Mono<Product> addProduct(String franchiseId, String branchId, String productName, int stock) {
        String productId = idGenerator.newId();
        return modifyFranchise(franchiseId, franchise -> franchise.updateBranch(branchId,
                        branch -> branch.addProduct(new Product(productId, productName, stock))))
                .map(franchise -> franchise.findBranch(branchId).findProduct(productId));
    }

    public Mono<Void> deleteProduct(String franchiseId, String branchId, String productId) {
        return modifyFranchise(franchiseId, franchise -> franchise.updateBranch(branchId,
                        branch -> branch.removeProduct(productId)))
                .then();
    }

    public Mono<Product> updateProductStock(String franchiseId, String branchId, String productId, int stock) {
        return updateProduct(franchiseId, branchId, productId, product -> product.withStock(stock));
    }

    public Mono<Product> updateProductName(String franchiseId, String branchId, String productId, String newName) {
        return updateProduct(franchiseId, branchId, productId, product -> product.withName(newName));
    }

    public Flux<BranchTopProduct> getTopStockProductByBranch(String franchiseId) {
        return findFranchise(franchiseId)
                .flatMapIterable(Franchise::branches)
                .flatMap(branch -> Mono.justOrEmpty(branch.productWithMostStock())
                        .map(product -> new BranchTopProduct(branch.id(), branch.name(), product)));
    }

    private Mono<Product> updateProduct(String franchiseId, String branchId, String productId,
                                        UnaryOperator<Product> change) {
        return modifyFranchise(franchiseId, franchise -> franchise.updateBranch(branchId,
                        branch -> branch.updateProduct(productId, change)))
                .map(franchise -> franchise.findBranch(branchId).findProduct(productId));
    }

    /**
     * Lee la franquicia, aplica el cambio y la guarda. Si otra peticion la modifico en medio
     * (version distinta), se vuelve a intentar leyendo el estado mas reciente.
     */
    private Mono<Franchise> modifyFranchise(String franchiseId, UnaryOperator<Franchise> change) {
        return Mono.defer(() -> findFranchise(franchiseId)
                        .map(change)
                        .flatMap(repository::save))
                .retryWhen(Retry.max(MAX_CONCURRENT_RETRIES)
                        .filter(ConcurrentUpdateException.class::isInstance)
                        .onRetryExhaustedThrow((spec, signal) -> signal.failure()));
    }

    private Mono<Franchise> findFranchise(String franchiseId) {
        return repository.findById(franchiseId)
                .switchIfEmpty(Mono.error(() -> new ResourceNotFoundException("Franchise", franchiseId)));
    }

    private Mono<Void> ensureFranchiseNameIsAvailable(String name) {
        return repository.existsByName(name)
                .flatMap(exists -> Boolean.TRUE.equals(exists)
                        ? Mono.<Void>error(new DuplicateResourceException("A franchise named '%s' already exists".formatted(name)))
                        : Mono.<Void>empty());
    }
}

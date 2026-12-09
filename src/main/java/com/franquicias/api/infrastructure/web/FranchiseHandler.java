package com.franquicias.api.infrastructure.web;

import com.franquicias.api.application.FranchiseUseCase;
import com.franquicias.api.infrastructure.web.dto.BranchResponse;
import com.franquicias.api.infrastructure.web.dto.FranchiseResponse;
import com.franquicias.api.infrastructure.web.dto.NameRequest;
import com.franquicias.api.infrastructure.web.dto.ProductRequest;
import com.franquicias.api.infrastructure.web.dto.ProductResponse;
import com.franquicias.api.infrastructure.web.dto.StockRequest;
import com.franquicias.api.infrastructure.web.dto.TopStockProductResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.server.ServerRequest;
import org.springframework.web.reactive.function.server.ServerResponse;
import org.springframework.web.util.UriComponentsBuilder;
import reactor.core.publisher.Mono;

import java.net.URI;

@Component
public class FranchiseHandler {

    private static final String FRANCHISE_ID = "franchiseId";
    private static final String BRANCH_ID = "branchId";
    private static final String PRODUCT_ID = "productId";

    private final FranchiseUseCase useCase;
    private final RequestValidator validator;

    public FranchiseHandler(FranchiseUseCase useCase, RequestValidator validator) {
        this.useCase = useCase;
        this.validator = validator;
    }

    public Mono<ServerResponse> createFranchise(ServerRequest request) {
        return validator.body(request, NameRequest.class)
                .flatMap(body -> useCase.createFranchise(body.name()))
                .map(FranchiseResponse::from)
                .flatMap(created -> ServerResponse
                        .created(location(request, created.id()))
                        .bodyValue(created));
    }

    public Mono<ServerResponse> getFranchises(ServerRequest request) {
        return ServerResponse.ok().body(
                useCase.getAllFranchises().map(FranchiseResponse::from), FranchiseResponse.class);
    }

    public Mono<ServerResponse> getFranchise(ServerRequest request) {
        return useCase.getFranchise(request.pathVariable(FRANCHISE_ID))
                .map(FranchiseResponse::from)
                .flatMap(franchise -> ServerResponse.ok().bodyValue(franchise));
    }

    public Mono<ServerResponse> updateFranchiseName(ServerRequest request) {
        return validator.body(request, NameRequest.class)
                .flatMap(body -> useCase.updateFranchiseName(request.pathVariable(FRANCHISE_ID), body.name()))
                .map(FranchiseResponse::from)
                .flatMap(franchise -> ServerResponse.ok().bodyValue(franchise));
    }

    public Mono<ServerResponse> addBranch(ServerRequest request) {
        return validator.body(request, NameRequest.class)
                .flatMap(body -> useCase.addBranch(request.pathVariable(FRANCHISE_ID), body.name()))
                .map(BranchResponse::from)
                .flatMap(branch -> ServerResponse
                        .created(location(request, branch.id()))
                        .bodyValue(branch));
    }

    public Mono<ServerResponse> updateBranchName(ServerRequest request) {
        return validator.body(request, NameRequest.class)
                .flatMap(body -> useCase.updateBranchName(
                        request.pathVariable(FRANCHISE_ID), request.pathVariable(BRANCH_ID), body.name()))
                .map(BranchResponse::from)
                .flatMap(branch -> ServerResponse.ok().bodyValue(branch));
    }

    public Mono<ServerResponse> addProduct(ServerRequest request) {
        return validator.body(request, ProductRequest.class)
                .flatMap(body -> useCase.addProduct(
                        request.pathVariable(FRANCHISE_ID), request.pathVariable(BRANCH_ID), body.name(), body.stock()))
                .map(ProductResponse::from)
                .flatMap(product -> ServerResponse
                        .created(location(request, product.id()))
                        .bodyValue(product));
    }

    public Mono<ServerResponse> deleteProduct(ServerRequest request) {
        return useCase.deleteProduct(
                        request.pathVariable(FRANCHISE_ID),
                        request.pathVariable(BRANCH_ID),
                        request.pathVariable(PRODUCT_ID))
                .then(ServerResponse.noContent().build());
    }

    public Mono<ServerResponse> updateProductStock(ServerRequest request) {
        return validator.body(request, StockRequest.class)
                .flatMap(body -> useCase.updateProductStock(
                        request.pathVariable(FRANCHISE_ID),
                        request.pathVariable(BRANCH_ID),
                        request.pathVariable(PRODUCT_ID),
                        body.stock()))
                .map(ProductResponse::from)
                .flatMap(product -> ServerResponse.ok().bodyValue(product));
    }

    public Mono<ServerResponse> updateProductName(ServerRequest request) {
        return validator.body(request, NameRequest.class)
                .flatMap(body -> useCase.updateProductName(
                        request.pathVariable(FRANCHISE_ID),
                        request.pathVariable(BRANCH_ID),
                        request.pathVariable(PRODUCT_ID),
                        body.name()))
                .map(ProductResponse::from)
                .flatMap(product -> ServerResponse.ok().bodyValue(product));
    }

    public Mono<ServerResponse> getTopStockProducts(ServerRequest request) {
        return useCase.getTopStockProductByBranch(request.pathVariable(FRANCHISE_ID))
                .map(TopStockProductResponse::from)
                .collectList()
                .flatMap(products -> ServerResponse.ok().bodyValue(products));
    }

    private static URI location(ServerRequest request, String id) {
        return UriComponentsBuilder.fromUri(request.uri())
                .path("/{id}")
                .buildAndExpand(id)
                .toUri();
    }
}

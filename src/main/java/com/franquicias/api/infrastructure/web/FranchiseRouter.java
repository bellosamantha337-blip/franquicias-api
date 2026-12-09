package com.franquicias.api.infrastructure.web;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.reactive.function.server.RouterFunction;
import org.springframework.web.reactive.function.server.ServerResponse;

import static org.springframework.web.reactive.function.server.RouterFunctions.route;

@Configuration
public class FranchiseRouter {

    static final String FRANCHISES = "/api/v1/franchises";
    private static final String FRANCHISE = FRANCHISES + "/{franchiseId}";
    private static final String BRANCHES = FRANCHISE + "/branches";
    private static final String BRANCH = BRANCHES + "/{branchId}";
    private static final String PRODUCTS = BRANCH + "/products";
    private static final String PRODUCT = PRODUCTS + "/{productId}";

    @Bean
    public RouterFunction<ServerResponse> franchiseRoutes(FranchiseHandler handler) {
        return route()
                .POST(FRANCHISES, handler::createFranchise)
                .GET(FRANCHISES, handler::getFranchises)
                .GET(FRANCHISE, handler::getFranchise)
                .PATCH(FRANCHISE + "/name", handler::updateFranchiseName)
                .GET(FRANCHISE + "/top-stock-products", handler::getTopStockProducts)
                .POST(BRANCHES, handler::addBranch)
                .PATCH(BRANCH + "/name", handler::updateBranchName)
                .POST(PRODUCTS, handler::addProduct)
                .DELETE(PRODUCT, handler::deleteProduct)
                .PATCH(PRODUCT + "/stock", handler::updateProductStock)
                .PATCH(PRODUCT + "/name", handler::updateProductName)
                .build();
    }
}

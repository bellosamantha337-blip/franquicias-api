package com.franquicias.api.infrastructure.web;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.franquicias.api.application.FranchiseUseCase;
import com.franquicias.api.domain.exception.DuplicateResourceException;
import com.franquicias.api.domain.exception.ResourceNotFoundException;
import com.franquicias.api.domain.model.Branch;
import com.franquicias.api.domain.model.BranchTopProduct;
import com.franquicias.api.domain.model.Franchise;
import com.franquicias.api.domain.model.Product;
import com.franquicias.api.infrastructure.web.error.GlobalErrorHandler;
import jakarta.validation.Validation;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.reactive.server.WebTestClient;
import org.springframework.web.reactive.function.server.HandlerStrategies;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.Map;

import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class FranchiseRouterTest {

    private static final String BASE = "/api/v1/franchises";

    private FranchiseUseCase useCase;
    private WebTestClient client;

    @BeforeEach
    void setUp() {
        useCase = mock(FranchiseUseCase.class);
        var validator = new RequestValidator(Validation.buildDefaultValidatorFactory().getValidator());
        var handler = new FranchiseHandler(useCase, validator);
        var mapper = new ObjectMapper()
                .registerModule(new JavaTimeModule())
                .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

        client = WebTestClient
                .bindToRouterFunction(new FranchiseRouter().franchiseRoutes(handler))
                .handlerStrategies(HandlerStrategies.builder()
                        .exceptionHandler(new GlobalErrorHandler(mapper))
                        .build())
                .build();
    }

    @Test
    void createFranchiseReturns201WithLocation() {
        when(useCase.createFranchise("Frisby")).thenReturn(Mono.just(Franchise.create("f1", "Frisby")));

        client.post().uri(BASE)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of("name", "Frisby"))
                .exchange()
                .expectStatus().isCreated()
                .expectHeader().valueMatches("Location", ".*/api/v1/franchises/f1$")
                .expectBody()
                .jsonPath("$.id").isEqualTo("f1")
                .jsonPath("$.name").isEqualTo("Frisby")
                .jsonPath("$.branches").isEmpty();
    }

    @Test
    void createFranchiseWithBlankNameReturns400() {
        client.post().uri(BASE)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of("name", " "))
                .exchange()
                .expectStatus().isBadRequest()
                .expectBody()
                .jsonPath("$.status").isEqualTo(400)
                .jsonPath("$.details[0]").isEqualTo("name is required");

        verifyNoInteractions(useCase);
    }

    @Test
    void createFranchiseWithoutBodyReturns400() {
        client.post().uri(BASE)
                .contentType(MediaType.APPLICATION_JSON)
                .exchange()
                .expectStatus().isBadRequest();
    }

    @Test
    void duplicatedFranchiseReturns409() {
        when(useCase.createFranchise("Frisby"))
                .thenReturn(Mono.error(new DuplicateResourceException("A franchise named 'Frisby' already exists")));

        client.post().uri(BASE)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of("name", "Frisby"))
                .exchange()
                .expectStatus().isEqualTo(409)
                .expectBody()
                .jsonPath("$.message").isEqualTo("A franchise named 'Frisby' already exists");
    }

    @Test
    void addBranchReturns201() {
        when(useCase.addBranch("f1", "Centro")).thenReturn(Mono.just(Branch.create("b1", "Centro")));

        client.post().uri(BASE + "/f1/branches")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of("name", "Centro"))
                .exchange()
                .expectStatus().isCreated()
                .expectBody()
                .jsonPath("$.id").isEqualTo("b1")
                .jsonPath("$.products").isEmpty();
    }

    @Test
    void addProductRejectsNegativeStock() {
        client.post().uri(BASE + "/f1/branches/b1/products")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of("name", "Pollo", "stock", -3))
                .exchange()
                .expectStatus().isBadRequest()
                .expectBody()
                .jsonPath("$.details[0]").isEqualTo("stock must be zero or greater");

        verifyNoInteractions(useCase);
    }

    @Test
    void addProductReturns201() {
        when(useCase.addProduct("f1", "b1", "Pollo", 12)).thenReturn(Mono.just(new Product("p1", "Pollo", 12)));

        client.post().uri(BASE + "/f1/branches/b1/products")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of("name", "Pollo", "stock", 12))
                .exchange()
                .expectStatus().isCreated()
                .expectBody()
                .jsonPath("$.stock").isEqualTo(12);
    }

    @Test
    void deleteProductReturns204() {
        when(useCase.deleteProduct("f1", "b1", "p1")).thenReturn(Mono.empty());

        client.delete().uri(BASE + "/f1/branches/b1/products/p1")
                .exchange()
                .expectStatus().isNoContent();
    }

    @Test
    void deleteUnknownProductReturns404() {
        when(useCase.deleteProduct("f1", "b1", "nope"))
                .thenReturn(Mono.error(new ResourceNotFoundException("Product", "nope")));

        client.delete().uri(BASE + "/f1/branches/b1/products/nope")
                .exchange()
                .expectStatus().isNotFound()
                .expectBody()
                .jsonPath("$.path").isEqualTo(BASE + "/f1/branches/b1/products/nope");
    }

    @Test
    void updateStockReturns200() {
        when(useCase.updateProductStock(anyString(), anyString(), anyString(), anyInt()))
                .thenReturn(Mono.just(new Product("p1", "Pollo", 99)));

        client.patch().uri(BASE + "/f1/branches/b1/products/p1/stock")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of("stock", 99))
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.stock").isEqualTo(99);
    }

    @Test
    void updateNamesReturn200() {
        when(useCase.updateFranchiseName("f1", "Nuevo")).thenReturn(Mono.just(Franchise.create("f1", "Nuevo")));
        when(useCase.updateBranchName("f1", "b1", "Nuevo")).thenReturn(Mono.just(Branch.create("b1", "Nuevo")));
        when(useCase.updateProductName("f1", "b1", "p1", "Nuevo")).thenReturn(Mono.just(new Product("p1", "Nuevo", 1)));

        for (String uri : new String[]{BASE + "/f1/name", BASE + "/f1/branches/b1/name", BASE + "/f1/branches/b1/products/p1/name"}) {
            client.patch().uri(uri)
                    .contentType(MediaType.APPLICATION_JSON)
                    .bodyValue(Map.of("name", "Nuevo"))
                    .exchange()
                    .expectStatus().isOk()
                    .expectBody()
                    .jsonPath("$.name").isEqualTo("Nuevo");
        }
    }

    @Test
    void topStockProductsReturnsBranchInfo() {
        when(useCase.getTopStockProductByBranch("f1")).thenReturn(Flux.just(
                new BranchTopProduct("b1", "Centro", new Product("p2", "Papas", 40)),
                new BranchTopProduct("b2", "Norte", new Product("p3", "Gaseosa", 7))));

        client.get().uri(BASE + "/f1/top-stock-products")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.length()").isEqualTo(2)
                .jsonPath("$[0].branchName").isEqualTo("Centro")
                .jsonPath("$[0].productName").isEqualTo("Papas")
                .jsonPath("$[0].stock").isEqualTo(40);
    }
}

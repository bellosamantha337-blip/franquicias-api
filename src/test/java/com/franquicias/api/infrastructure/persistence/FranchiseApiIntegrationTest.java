package com.franquicias.api.infrastructure.persistence;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.MediaType;
import org.springframework.test.web.reactive.server.WebTestClient;
import org.testcontainers.containers.MongoDBContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.Map;

/**
 * Prueba de punta a punta contra un MongoDB real levantado con Testcontainers.
 * Si la maquina no tiene Docker disponible la prueba se omite.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Testcontainers(disabledWithoutDocker = true)
class FranchiseApiIntegrationTest {

    @Container
    @ServiceConnection
    static MongoDBContainer mongo = new MongoDBContainer("mongo:7.0");

    @Autowired
    private WebTestClient client;

    @Test
    void fullFlow() {
        String franchiseId = createAndGetId("/api/v1/franchises", Map.of("name", "Frisby IT"));
        String centro = createAndGetId("/api/v1/franchises/" + franchiseId + "/branches", Map.of("name", "Centro"));
        String norte = createAndGetId("/api/v1/franchises/" + franchiseId + "/branches", Map.of("name", "Norte"));

        String productsCentro = "/api/v1/franchises/" + franchiseId + "/branches/" + centro + "/products";
        String pollo = createAndGetId(productsCentro, Map.of("name", "Pollo", "stock", 10));
        String papas = createAndGetId(productsCentro, Map.of("name", "Papas", "stock", 3));
        createAndGetId("/api/v1/franchises/" + franchiseId + "/branches/" + norte + "/products",
                Map.of("name", "Gaseosa", "stock", 25));

        client.patch().uri(productsCentro + "/" + papas + "/stock")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of("stock", 50))
                .exchange()
                .expectStatus().isOk();

        client.delete().uri(productsCentro + "/" + pollo)
                .exchange()
                .expectStatus().isNoContent();

        client.get().uri("/api/v1/franchises/" + franchiseId + "/top-stock-products")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.length()").isEqualTo(2)
                .jsonPath("$[?(@.branchName == 'Centro')].productName").isEqualTo("Papas")
                .jsonPath("$[?(@.branchName == 'Norte')].stock").isEqualTo(25);

        client.post().uri("/api/v1/franchises")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of("name", "frisby it"))
                .exchange()
                .expectStatus().isEqualTo(409);
    }

    private String createAndGetId(String uri, Map<String, Object> body) {
        return client.post().uri(uri)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(body)
                .exchange()
                .expectStatus().isCreated()
                .expectBody(Map.class)
                .returnResult()
                .getResponseBody()
                .get("id")
                .toString();
    }
}

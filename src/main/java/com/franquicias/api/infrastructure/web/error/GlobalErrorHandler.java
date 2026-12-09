package com.franquicias.api.infrastructure.web.error;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.franquicias.api.domain.exception.ConcurrentUpdateException;
import com.franquicias.api.domain.exception.DuplicateResourceException;
import com.franquicias.api.domain.exception.InvalidDataException;
import com.franquicias.api.domain.exception.ResourceNotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.web.reactive.error.ErrorWebExceptionHandler;
import org.springframework.core.annotation.Order;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.ServerWebInputException;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;

/**
 * Traduce las excepciones de dominio y de entrada a respuestas JSON con un formato unico.
 * Se registra antes que el manejador por defecto de Spring Boot (orden -2).
 */
@Component
@Order(-2)
public class GlobalErrorHandler implements ErrorWebExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalErrorHandler.class);

    private final ObjectMapper objectMapper;

    public GlobalErrorHandler(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public Mono<Void> handle(ServerWebExchange exchange, Throwable ex) {
        HttpStatusCode status = resolveStatus(ex);
        String message = resolveMessage(ex, status);
        List<String> details = ex instanceof InvalidRequestException invalid ? invalid.getDetails() : List.of();

        if (status.is5xxServerError()) {
            log.error("Unexpected error processing {}", exchange.getRequest().getPath(), ex);
        } else {
            log.debug("Request {} failed: {}", exchange.getRequest().getPath(), message);
        }

        ErrorResponse body = new ErrorResponse(
                Instant.now(),
                status.value(),
                reasonPhrase(status),
                message,
                exchange.getRequest().getPath().value(),
                details);

        var response = exchange.getResponse();
        response.setStatusCode(status);
        response.getHeaders().setContentType(MediaType.APPLICATION_JSON);
        DataBuffer buffer = response.bufferFactory().wrap(toJson(body));
        return response.writeWith(Mono.just(buffer));
    }

    private HttpStatusCode resolveStatus(Throwable ex) {
        if (ex instanceof ResourceNotFoundException) {
            return HttpStatus.NOT_FOUND;
        }
        if (ex instanceof DuplicateResourceException || ex instanceof ConcurrentUpdateException) {
            return HttpStatus.CONFLICT;
        }
        if (ex instanceof InvalidDataException || ex instanceof InvalidRequestException) {
            return HttpStatus.BAD_REQUEST;
        }
        if (ex instanceof ResponseStatusException rse) {
            return rse.getStatusCode();
        }
        return HttpStatus.INTERNAL_SERVER_ERROR;
    }

    private String resolveMessage(Throwable ex, HttpStatusCode status) {
        if (status.is5xxServerError()) {
            return "Unexpected error, please try again later";
        }
        if (ex instanceof ServerWebInputException) {
            return "Malformed request body";
        }
        if (ex instanceof ResponseStatusException rse) {
            return rse.getReason() != null ? rse.getReason() : reasonPhrase(status);
        }
        return ex.getMessage();
    }

    private static String reasonPhrase(HttpStatusCode status) {
        HttpStatus known = HttpStatus.resolve(status.value());
        return known != null ? known.getReasonPhrase() : "Error";
    }

    private byte[] toJson(ErrorResponse body) {
        try {
            return objectMapper.writeValueAsBytes(body);
        } catch (JsonProcessingException e) {
            return ("{\"status\":" + body.status() + "}").getBytes(StandardCharsets.UTF_8);
        }
    }
}

package com.franquicias.api.infrastructure.web;

import com.franquicias.api.infrastructure.web.error.InvalidRequestException;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.server.ServerRequest;
import reactor.core.publisher.Mono;

import java.util.List;
import java.util.Set;

@Component
public class RequestValidator {

    private final Validator validator;

    public RequestValidator(Validator validator) {
        this.validator = validator;
    }

    public <T> Mono<T> body(ServerRequest request, Class<T> type) {
        return request.bodyToMono(type)
                .switchIfEmpty(Mono.error(() -> new InvalidRequestException("Request body is required")))
                .flatMap(this::validate);
    }

    private <T> Mono<T> validate(T body) {
        Set<ConstraintViolation<T>> violations = validator.validate(body);
        if (violations.isEmpty()) {
            return Mono.just(body);
        }
        List<String> details = violations.stream()
                .map(ConstraintViolation::getMessage)
                .sorted()
                .toList();
        return Mono.error(new InvalidRequestException("Invalid request", details));
    }
}

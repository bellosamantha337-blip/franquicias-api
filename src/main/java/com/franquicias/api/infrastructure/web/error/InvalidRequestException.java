package com.franquicias.api.infrastructure.web.error;

import java.util.List;

public class InvalidRequestException extends RuntimeException {

    private final List<String> details;

    public InvalidRequestException(String message, List<String> details) {
        super(message);
        this.details = List.copyOf(details);
    }

    public InvalidRequestException(String message) {
        this(message, List.of());
    }

    public List<String> getDetails() {
        return details;
    }
}

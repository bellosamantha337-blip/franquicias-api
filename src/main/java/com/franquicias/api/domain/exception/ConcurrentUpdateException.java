package com.franquicias.api.domain.exception;

public class ConcurrentUpdateException extends DomainException {

    public ConcurrentUpdateException(String franchiseId) {
        super("Franchise '%s' was modified by another request, please retry".formatted(franchiseId));
    }
}

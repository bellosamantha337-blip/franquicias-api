package com.franquicias.api.domain.port;

@FunctionalInterface
public interface IdGenerator {

    String newId();
}

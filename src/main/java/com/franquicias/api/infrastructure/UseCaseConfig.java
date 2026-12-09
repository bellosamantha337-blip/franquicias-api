package com.franquicias.api.infrastructure;

import com.franquicias.api.application.FranchiseUseCase;
import com.franquicias.api.domain.port.FranchiseRepository;
import com.franquicias.api.domain.port.IdGenerator;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.UUID;

/**
 * La capa de aplicacion no depende de Spring, por eso los casos de uso se registran aqui.
 */
@Configuration
public class UseCaseConfig {

    @Bean
    public IdGenerator idGenerator() {
        return () -> UUID.randomUUID().toString();
    }

    @Bean
    public FranchiseUseCase franchiseUseCase(FranchiseRepository repository, IdGenerator idGenerator) {
        return new FranchiseUseCase(repository, idGenerator);
    }
}

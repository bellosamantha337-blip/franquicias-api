package com.franquicias.api.infrastructure.persistence;

import com.franquicias.api.domain.exception.ConcurrentUpdateException;
import com.franquicias.api.domain.exception.DuplicateResourceException;
import com.franquicias.api.domain.model.Franchise;
import com.franquicias.api.domain.port.FranchiseRepository;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Repository
public class MongoFranchiseRepositoryAdapter implements FranchiseRepository {

    private final FranchiseMongoRepository mongoRepository;

    public MongoFranchiseRepositoryAdapter(FranchiseMongoRepository mongoRepository) {
        this.mongoRepository = mongoRepository;
    }

    @Override
    public Mono<Franchise> save(Franchise franchise) {
        return Mono.fromCallable(() -> FranchiseDocumentMapper.toDocument(franchise))
                .flatMap(mongoRepository::save)
                .map(FranchiseDocumentMapper::toDomain)
                .onErrorMap(OptimisticLockingFailureException.class,
                        e -> new ConcurrentUpdateException(franchise.id()))
                .onErrorMap(DuplicateKeyException.class,
                        e -> new DuplicateResourceException("A franchise named '%s' already exists".formatted(franchise.name())));
    }

    @Override
    public Mono<Franchise> findById(String id) {
        return mongoRepository.findById(id).map(FranchiseDocumentMapper::toDomain);
    }

    @Override
    public Flux<Franchise> findAll() {
        return mongoRepository.findAll().map(FranchiseDocumentMapper::toDomain);
    }

    @Override
    public Mono<Boolean> existsByName(String name) {
        return mongoRepository.existsByNameIgnoreCase(name);
    }
}

package com.franquicias.api.application;

import com.franquicias.api.domain.exception.ConcurrentUpdateException;
import com.franquicias.api.domain.exception.DuplicateResourceException;
import com.franquicias.api.domain.exception.ResourceNotFoundException;
import com.franquicias.api.domain.model.Branch;
import com.franquicias.api.domain.model.BranchTopProduct;
import com.franquicias.api.domain.model.Franchise;
import com.franquicias.api.domain.model.Product;
import com.franquicias.api.domain.port.FranchiseRepository;
import com.franquicias.api.domain.port.IdGenerator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class FranchiseUseCaseTest {

    @Mock
    private FranchiseRepository repository;

    private FranchiseUseCase useCase;
    private final AtomicInteger sequence = new AtomicInteger();

    @BeforeEach
    void setUp() {
        IdGenerator ids = () -> "id-" + sequence.incrementAndGet();
        useCase = new FranchiseUseCase(repository, ids);
    }

    @Test
    void createsFranchiseWhenNameIsFree() {
        when(repository.existsByName("Frisby")).thenReturn(Mono.just(false));
        when(repository.save(any())).thenAnswer(inv -> Mono.just(inv.getArgument(0)));

        StepVerifier.create(useCase.createFranchise("Frisby"))
                .assertNext(f -> {
                    assertThat(f.id()).isEqualTo("id-1");
                    assertThat(f.name()).isEqualTo("Frisby");
                    assertThat(f.branches()).isEmpty();
                })
                .verifyComplete();
    }

    @Test
    void doesNotCreateFranchiseWithDuplicatedName() {
        when(repository.existsByName("Frisby")).thenReturn(Mono.just(true));

        StepVerifier.create(useCase.createFranchise("Frisby"))
                .expectError(DuplicateResourceException.class)
                .verify();

        verify(repository, never()).save(any());
    }

    @Test
    void addsBranchToExistingFranchise() {
        when(repository.findById("f1")).thenReturn(Mono.just(Franchise.create("f1", "Frisby")));
        when(repository.save(any())).thenAnswer(inv -> Mono.just(inv.getArgument(0)));

        StepVerifier.create(useCase.addBranch("f1", "Usaquen"))
                .assertNext(b -> {
                    assertThat(b.id()).isEqualTo("id-1");
                    assertThat(b.name()).isEqualTo("Usaquen");
                })
                .verifyComplete();
    }

    @Test
    void failsWhenFranchiseDoesNotExist() {
        when(repository.findById("missing")).thenReturn(Mono.empty());

        StepVerifier.create(useCase.addBranch("missing", "Usaquen"))
                .expectError(ResourceNotFoundException.class)
                .verify();
    }

    @Test
    void addsProductToBranch() {
        when(repository.findById("f1")).thenReturn(Mono.just(franchiseWithBranch()));
        when(repository.save(any())).thenAnswer(inv -> Mono.just(inv.getArgument(0)));

        StepVerifier.create(useCase.addProduct("f1", "b1", "Pollo asado", 20))
                .assertNext(p -> {
                    assertThat(p.name()).isEqualTo("Pollo asado");
                    assertThat(p.stock()).isEqualTo(20);
                })
                .verifyComplete();
    }

    @Test
    void deletesProductAndPersistsChange() {
        Franchise franchise = franchiseWithBranch()
                .updateBranch("b1", b -> b.addProduct(new Product("p1", "Pollo", 4)));
        when(repository.findById("f1")).thenReturn(Mono.just(franchise));
        when(repository.save(any())).thenAnswer(inv -> Mono.just(inv.getArgument(0)));

        StepVerifier.create(useCase.deleteProduct("f1", "b1", "p1")).verifyComplete();

        ArgumentCaptor<Franchise> saved = ArgumentCaptor.forClass(Franchise.class);
        verify(repository).save(saved.capture());
        assertThat(saved.getValue().findBranch("b1").products()).isEmpty();
    }

    @Test
    void updatesStock() {
        Franchise franchise = franchiseWithBranch()
                .updateBranch("b1", b -> b.addProduct(new Product("p1", "Pollo", 4)));
        when(repository.findById("f1")).thenReturn(Mono.just(franchise));
        when(repository.save(any())).thenAnswer(inv -> Mono.just(inv.getArgument(0)));

        StepVerifier.create(useCase.updateProductStock("f1", "b1", "p1", 50))
                .assertNext(p -> assertThat(p.stock()).isEqualTo(50))
                .verifyComplete();
    }

    @Test
    void retriesWhenThereIsAConcurrentUpdate() {
        when(repository.findById("f1")).thenReturn(Mono.just(Franchise.create("f1", "Frisby")));
        when(repository.save(any()))
                .thenReturn(Mono.error(new ConcurrentUpdateException("f1")))
                .thenAnswer(inv -> Mono.just(inv.getArgument(0)));

        StepVerifier.create(useCase.addBranch("f1", "Usaquen"))
                .expectNextCount(1)
                .verifyComplete();

        verify(repository, times(2)).save(any());
    }

    @Test
    void renamesFranchiseOnlyIfNewNameIsFree() {
        when(repository.findById("f1")).thenReturn(Mono.just(Franchise.create("f1", "Frisby")));
        when(repository.existsByName("Kokoriko")).thenReturn(Mono.just(true));

        StepVerifier.create(useCase.updateFranchiseName("f1", "Kokoriko"))
                .expectError(DuplicateResourceException.class)
                .verify();
    }

    @Test
    void returnsTopStockProductPerBranchSkippingEmptyBranches() {
        Franchise franchise = new Franchise("f1", "Frisby", List.of(
                new Branch("b1", "Centro", List.of(new Product("p1", "Pollo", 10), new Product("p2", "Papas", 40))),
                new Branch("b2", "Norte", List.of(new Product("p3", "Gaseosa", 7))),
                new Branch("b3", "Sur", List.of())), 1L);
        when(repository.findById("f1")).thenReturn(Mono.just(franchise));

        StepVerifier.create(useCase.getTopStockProductByBranch("f1").collectList())
                .assertNext(list -> assertThat(list)
                        .extracting(BranchTopProduct::branchName, t -> t.product().name())
                        .containsExactlyInAnyOrder(
                                tuple("Centro", "Papas"),
                                tuple("Norte", "Gaseosa")))
                .verifyComplete();
    }

    private static Franchise franchiseWithBranch() {
        return Franchise.create("f1", "Frisby").addBranch(Branch.create("b1", "Centro"));
    }
}

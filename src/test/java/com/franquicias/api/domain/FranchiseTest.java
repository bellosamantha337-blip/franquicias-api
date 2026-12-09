package com.franquicias.api.domain;

import com.franquicias.api.domain.exception.DuplicateResourceException;
import com.franquicias.api.domain.exception.InvalidDataException;
import com.franquicias.api.domain.exception.ResourceNotFoundException;
import com.franquicias.api.domain.model.Branch;
import com.franquicias.api.domain.model.Franchise;
import com.franquicias.api.domain.model.Product;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class FranchiseTest {

    @Test
    void addBranchKeepsOriginalUntouched() {
        Franchise original = Franchise.create("f1", "Frisby");

        Franchise updated = original.addBranch(Branch.create("b1", "Chapinero"));

        assertThat(original.branches()).isEmpty();
        assertThat(updated.branches()).extracting(Branch::name).containsExactly("Chapinero");
    }

    @Test
    void rejectsDuplicatedBranchNameIgnoringCase() {
        Franchise franchise = Franchise.create("f1", "Frisby").addBranch(Branch.create("b1", "Chapinero"));

        assertThatThrownBy(() -> franchise.addBranch(Branch.create("b2", "  chapinero ")))
                .isInstanceOf(DuplicateResourceException.class);
    }

    @Test
    void renamingBranchToItsOwnNameIsAllowed() {
        Franchise franchise = Franchise.create("f1", "Frisby").addBranch(Branch.create("b1", "Chapinero"));

        Franchise updated = franchise.updateBranch("b1", b -> b.withName("CHAPINERO"));

        assertThat(updated.findBranch("b1").name()).isEqualTo("CHAPINERO");
    }

    @Test
    void unknownBranchThrowsNotFound() {
        Franchise franchise = Franchise.create("f1", "Frisby");

        assertThatThrownBy(() -> franchise.findBranch("nope"))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("nope");
    }

    @Test
    void productStockCannotBeNegative() {
        assertThatThrownBy(() -> new Product("p1", "Pollo", -1))
                .isInstanceOf(InvalidDataException.class);
    }

    @Test
    void blankNamesAreRejected() {
        assertThatThrownBy(() -> Franchise.create("f1", " ")).isInstanceOf(InvalidDataException.class);
        assertThatThrownBy(() -> Branch.create("b1", null)).isInstanceOf(InvalidDataException.class);
    }

    @Test
    void removeProductFromBranch() {
        Branch branch = Branch.create("b1", "Centro")
                .addProduct(new Product("p1", "Pollo", 10))
                .addProduct(new Product("p2", "Papas", 5));

        Branch updated = branch.removeProduct("p1");

        assertThat(updated.products()).extracting(Product::id).containsExactly("p2");
    }

    @Test
    void productWithMostStockBreaksTiesAlphabetically() {
        Branch branch = new Branch("b1", "Centro", List.of(
                new Product("p1", "Gaseosa", 30),
                new Product("p2", "Arepa", 30),
                new Product("p3", "Pollo", 12)));

        assertThat(branch.productWithMostStock()).get()
                .extracting(Product::name)
                .isEqualTo("Arepa");
    }

    @Test
    void branchWithoutProductsHasNoTopProduct() {
        assertThat(Branch.create("b1", "Centro").productWithMostStock()).isEmpty();
    }
}

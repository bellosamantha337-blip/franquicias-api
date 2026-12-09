package com.franquicias.api.domain.model;

import com.franquicias.api.domain.exception.DuplicateResourceException;
import com.franquicias.api.domain.exception.InvalidDataException;
import com.franquicias.api.domain.exception.ResourceNotFoundException;

import java.util.ArrayList;
import java.util.List;
import java.util.function.UnaryOperator;

/**
 * Raiz del agregado. Las sucursales y productos solo se modifican a traves de la franquicia,
 * asi las reglas (nombres unicos, stock no negativo) quedan en un solo lugar.
 *
 * @param version usada para control de concurrencia optimista; es null mientras no se ha persistido.
 */
public record Franchise(String id, String name, List<Branch> branches, Long version) {

    public Franchise {
        if (name == null || name.isBlank()) {
            throw new InvalidDataException("Franchise name is required");
        }
        name = name.trim();
        branches = branches == null ? List.of() : List.copyOf(branches);
    }

    public static Franchise create(String id, String name) {
        return new Franchise(id, name, List.of(), null);
    }

    public Franchise withName(String newName) {
        return new Franchise(id, newName, branches, version);
    }

    public Franchise addBranch(Branch branch) {
        ensureBranchNameIsAvailable(branch.name(), null);
        List<Branch> updated = new ArrayList<>(branches);
        updated.add(branch);
        return new Franchise(id, name, updated, version);
    }

    public Franchise updateBranch(String branchId, UnaryOperator<Branch> change) {
        Branch updatedBranch = change.apply(findBranch(branchId));
        ensureBranchNameIsAvailable(updatedBranch.name(), branchId);
        return new Franchise(id, name, branches.stream()
                .map(b -> b.id().equals(branchId) ? updatedBranch : b)
                .toList(), version);
    }

    public Branch findBranch(String branchId) {
        return branches.stream()
                .filter(b -> b.id().equals(branchId))
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Branch", branchId));
    }

    private void ensureBranchNameIsAvailable(String branchName, String excludedId) {
        boolean taken = branches.stream()
                .filter(b -> !b.id().equals(excludedId))
                .anyMatch(b -> b.name().equalsIgnoreCase(branchName));
        if (taken) {
            throw new DuplicateResourceException(
                    "A branch named '%s' already exists in franchise '%s'".formatted(branchName, name));
        }
    }
}

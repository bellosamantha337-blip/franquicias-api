package com.franquicias.api.infrastructure.web.dto;

import com.franquicias.api.domain.model.Franchise;

import java.util.List;

public record FranchiseResponse(String id, String name, List<BranchResponse> branches) {

    public static FranchiseResponse from(Franchise franchise) {
        return new FranchiseResponse(franchise.id(), franchise.name(),
                franchise.branches().stream().map(BranchResponse::from).toList());
    }
}

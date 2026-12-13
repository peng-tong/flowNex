package com.flownex.inventory.domain;

import com.flownex.shared.domain.Quantity;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public class StockAllocationPolicy {

    public List<StockAllocation> allocate(List<StockCandidate> candidates, long requiredQuantity) {
        long demand = Quantity.of(requiredQuantity).value();
        List<StockCandidate> orderedCandidates = candidates.stream()
                .sorted(Comparator.comparingLong(StockCandidate::locationId))
                .toList();

        long totalAvailable = orderedCandidates.stream()
                .mapToLong(StockCandidate::availableQuantity)
                .reduce(0, Math::addExact);
        if (totalAvailable < demand) {
            throw new IllegalArgumentException("insufficient available stock");
        }

        List<StockAllocation> allocations = new ArrayList<>();
        long remaining = demand;
        for (StockCandidate candidate : orderedCandidates) {
            if (remaining == 0) {
                break;
            }
            long allocated = Math.min(remaining, candidate.availableQuantity());
            if (allocated > 0) {
                allocations.add(new StockAllocation(candidate.locationId(), allocated));
                remaining -= allocated;
            }
        }
        return List.copyOf(allocations);
    }
}

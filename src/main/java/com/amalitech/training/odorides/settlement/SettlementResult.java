package com.amalitech.training.odorides.settlement;

import java.util.Map;
import java.util.Set;

public record SettlementResult(Map<String, Long> earnings, long poolFareSum, Set<String> notes) {
    public SettlementResult {
        earnings = Map.copyOf(earnings);
        notes = Set.copyOf(notes);
    }

    public long totalPaid() {
        return earnings.values().stream().mapToLong(Long::longValue).sum();
    }
}

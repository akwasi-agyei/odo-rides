package com.amalitech.training.odorides.cli;

import com.amalitech.training.odorides.settlement.SettlementResult;
import java.util.TreeMap;

public final class SettlementReport {
    private SettlementReport() {}

    public static void print(SettlementResult result) {
        System.out.println("Earnings per driver (pesewas):");
        new TreeMap<>(result.earnings()).forEach((k, v) -> System.out.println("  " + k + ": " + v));
        System.out.println("Pool fares collected: " + result.poolFareSum() + " (" + result.notes().size() + " pool trips)");
        System.out.println("Total paid to drivers: " + result.totalPaid());
    }

}

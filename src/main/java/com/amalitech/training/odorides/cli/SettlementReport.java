package com.amalitech.training.odorides.cli;

import com.amalitech.training.odorides.settlement.SettlementResult;
import java.io.PrintStream;
import java.util.TreeMap;

public final class SettlementReport {
    private SettlementReport() {}

    public static void print(SettlementResult result, PrintStream output) {
        output.println("Earnings per driver (pesewas):");
        new TreeMap<>(result.earnings()).forEach((k, v) -> output.println("  " + k + ": " + v));
        output.println("Pool fares collected: " + result.poolFareSum() + " (" + result.notes().size() + " pool trips)");
        output.println("Total paid to drivers: " + result.totalPaid());
    }
}

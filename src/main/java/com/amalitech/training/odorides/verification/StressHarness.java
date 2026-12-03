package com.amalitech.training.odorides.verification;

import com.amalitech.training.odorides.settlement.FileTaskException;
import com.amalitech.training.odorides.settlement.LogReaders;
import com.amalitech.training.odorides.settlement.SettlementResult;
import com.amalitech.training.odorides.settlement.SettlementService;
import com.amalitech.training.odorides.settlement.TripLogFiles;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

public final class StressHarness {
    private final SettlementService settlement;
    private final LogReaders readers;

    private final PrintStream output;

    public StressHarness(SettlementService settlement, LogReaders readers, PrintStream output) {
        this.settlement = settlement;
        this.readers = readers;
        this.output = output;
    }

    public void run(Path directory, int runs, int threads) throws Exception {
        String[] expected = Files.readString(directory.resolve("EXPECTED.txt")).trim().split(",");
        long expGrand = Long.parseLong(expected[0]), expScalar = Long.parseLong(expected[1]);
        int expWarnings = Integer.parseInt(expected[2]);
        int startingOpens = readers.openedCount();
        int startingCloses = readers.closedCount();
        List<Path> files = TripLogFiles.list(directory);
        Map<String, Long> expectedPayouts;
        try {
            expectedPayouts = SequentialPayoutReference.calculate(files);
        } catch (IOException e) {
            throw new IOException("Could not compute sequential payout reference: " + e.getMessage(), e);
        }
        int wrong = 0, crashedRuns = 0, shown = 0;
        for (int i = 0; i < runs; i++) {
            SettlementResult result;
            try {
                result = settlement.settle(files, threads);
            } catch (FileTaskException e) {
                crashedRuns++;
                wrong++;
                if (shown++ < 10) {
                    output.println("run " + i + ": file task failed");
                    e.printStackTrace(output);
                }
                continue;
            }
            long grand = result.totalPaid();
            boolean driverMismatch = !result.earnings().equals(expectedPayouts);
            boolean bad = grand != expGrand || result.poolFareSum() != expScalar
                    || result.notes().size() != expWarnings || driverMismatch;
            if (bad) wrong++;
            if (bad && shown++ < 10) {
                output.println("run " + i + ": grand " + grand + " (expected " + expGrand + "), pool fares "
                        + result.poolFareSum() + " (expected " + expScalar + "), pool settlement notes " + result.notes().size()
                        + " (expected " + expWarnings + ")");
                if (driverMismatch) {
                    output.println("  driver payouts " + new TreeMap<>(result.earnings())
                            + " (expected " + expectedPayouts + ")");
                }
            }
        }
        output.println("--- " + runs + " runs on " + threads + " threads: " + wrong + " wrong, "
                + crashedRuns + " with a failed file task, " + (runs - wrong) + " correct");
        output.println("--- log readers opened: " + (readers.openedCount() - startingOpens)
                + ", closed: " + (readers.closedCount() - startingCloses));
    }
}

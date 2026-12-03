package com.amalitech.training.odorides.verification;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.amalitech.training.odorides.settlement.LogReaders;
import com.amalitech.training.odorides.settlement.SettlementResult;
import com.amalitech.training.odorides.settlement.SettlementService;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class StressHarnessTest {
    @TempDir Path directory;

    @Test
    void flagsOffsettingDriverErrorsWithMatchingGrandTotal() throws Exception {
        Files.writeString(directory.resolve("EXPECTED.txt"), "150,100,1\n");
        Files.writeString(directory.resolve("trips.log"), "A,T1,STANDARD,100\nB,T2,POOL,100\n");
        SettlementService service = new SettlementService(
                path -> new SettlementResult(Map.of("A", 81L, "B", 69L), 100, Set.of("pool note")),
                Duration.ofSeconds(5));
        ByteArrayOutputStream output = new ByteArrayOutputStream();

        new StressHarness(service, new LogReaders(), new PrintStream(output)).run(directory, 1, 1);

        assertTrue(output.toString().contains("driver payouts {A=81, B=69} (expected {A=80, B=70})"));
        assertTrue(output.toString().contains("1 wrong, 0 with a failed file task, 0 correct"));
    }

    @Test
    void distinguishesInvalidReferenceInputFromWorkerFailures() throws Exception {
        Files.writeString(directory.resolve("EXPECTED.txt"), "0,0,0\n");
        Path file = Files.writeString(directory.resolve("bad.log"), "A,T1,POOL\n");
        SettlementService service = new SettlementService(path -> {
            throw new AssertionError("Worker started before the reference was validated");
        }, Duration.ofSeconds(5));
        StressHarness harness = new StressHarness(service, new LogReaders(), System.out);

        IOException error = assertThrows(IOException.class, () -> harness.run(directory, 1, 1));

        assertTrue(error.getMessage().contains("Could not compute sequential payout reference"));
        assertTrue(error.getMessage().contains(file + ":1: expected 4 CSV fields"));
    }
}

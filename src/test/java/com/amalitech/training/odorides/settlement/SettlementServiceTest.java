package com.amalitech.training.odorides.settlement;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeoutException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SettlementServiceTest {
    private static final Duration TEST_TIMEOUT = Duration.ofSeconds(5);

    @TempDir Path directory;
    private final LogReaders readers = new LogReaders();
    private final SettlementService service = new SettlementService(new TripLogProcessor(readers), TEST_TIMEOUT);

    @Test
    void mergesBothPayoutsAndPoolFaresButDeduplicatesNotesAcrossFiles() throws Exception {
        Path first = Files.writeString(directory.resolve("first.log"), "A,T1,POOL,3\nB,T2,STANDARD,3\n");
        Path second = Files.writeString(directory.resolve("second.log"), "A,T1,POOL,3\nB,T3,STANDARD,3\n");

        SettlementResult result = service.settle(List.of(first, second), 2);

        assertEquals(Map.of("A", 4L, "B", 4L), result.earnings());
        assertEquals(6, result.poolFareSum());
        assertEquals(1, result.notes().size());
        assertEquals(2, readers.openedCount());
        assertEquals(2, readers.closedCount());
    }

    @Test
    void wrapsMalformedFareInFileTaskFailure() throws Exception {
        Path file = Files.writeString(directory.resolve("bad.log"), "A,T1,POOL,bad\n");

        FileTaskException error = assertThrows(FileTaskException.class, () -> service.settle(List.of(file), 1));

        assertTrue(error.getMessage().contains(file.toString()));
        IOException cause = assertInstanceOf(IOException.class, error.getCause());
        assertTrue(cause.getMessage().contains(file + ":1:"));
        assertInstanceOf(NumberFormatException.class, cause.getCause());
        assertEquals(1, readers.closedCount());
    }

    @Test
    void reportsTimedOutFileAndPreservesTimeoutCause() {
        Path file = directory.resolve("blocked.log");
        CountDownLatch blocked = new CountDownLatch(1);
        SettlementService timedService = new SettlementService(path -> {
            blocked.await();
            return new SettlementResult(Map.of(), 0, Set.of());
        }, Duration.ofMillis(100));

        TimeoutException error = assertThrows(TimeoutException.class,
                () -> timedService.settle(List.of(file), 1));

        assertTrue(error.getMessage().contains(file.toString()));
        assertInstanceOf(TimeoutException.class, error.getCause());
    }
}

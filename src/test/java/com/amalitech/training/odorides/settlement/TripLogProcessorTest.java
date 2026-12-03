package com.amalitech.training.odorides.settlement;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TripLogProcessorTest {
    @TempDir Path directory;
    private final LogReaders readers = new LogReaders();
    private final TripLogProcessor processor = new TripLogProcessor(readers);

    @Test
    void roundsEachTripAndCollectsPoolContributions() throws Exception {
        Path file = Files.writeString(directory.resolve("trips.log"), """
                A,T1,STANDARD,3
                A,T2,STANDARD,3
                B,T3,POOL,3
                B,T3,POOL,3
                """);

        SettlementResult result = processor.process(file);

        assertEquals(Map.of("A", 4L, "B", 4L), result.earnings());
        assertEquals(6, result.poolFareSum());
        assertEquals(Set.of("Pool trip T3 for B: fare 3, driver share 70%"), result.notes());
        assertEquals(1, readers.openedCount());
        assertEquals(1, readers.closedCount());
    }

    @Test
    void rejectsShortRowsWithFileAndLine() throws Exception {
        assertTrue(processInvalidRow("A,T2,POOL").getMessage().contains("expected 4 CSV fields, found 3"));
    }

    @Test
    void preservesInvalidFareCause() throws Exception {
        IOException error = processInvalidRow("A,T2,POOL,broken");
        assertTrue(error.getMessage().contains("invalid fare 'broken'"));
        assertInstanceOf(NumberFormatException.class, error.getCause());
    }

    @Test
    void rejectsUnknownTripCodes() throws Exception {
        assertTrue(processInvalidRow("A,T2,DELIVERY,3").getMessage().contains("unknown trip code 'DELIVERY'"));
    }

    private IOException processInvalidRow(String row) throws IOException {
        Path file = Files.writeString(directory.resolve("bad.log"), "A,T1,STANDARD,3\n" + row + "\n");
        IOException error = assertThrows(IOException.class, () -> processor.process(file));
        assertTrue(error.getMessage().contains(file + ":2:"));
        assertEquals(1, readers.openedCount());
        assertEquals(1, readers.closedCount());
        return error;
    }
}

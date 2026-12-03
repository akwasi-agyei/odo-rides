package com.amalitech.training.odorides.settlement;

import java.io.BufferedReader;
import java.io.IOException;
import java.util.concurrent.atomic.AtomicInteger;

final class CountedLogReader extends BufferedReader {
    private final AtomicInteger closedCount;
    private boolean closed; // Each file task exclusively owns its reader.

    CountedLogReader(BufferedReader reader, AtomicInteger closedCount) {
        super(reader);
        this.closedCount = closedCount;
    }

    @Override
    public void close() throws IOException {
        if (!closed) {
            super.close();
            closed = true;
            closedCount.incrementAndGet();
        }
    }
}

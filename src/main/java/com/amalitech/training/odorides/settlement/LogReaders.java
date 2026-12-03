package com.amalitech.training.odorides.settlement;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicInteger;

public final class LogReaders {
    private final AtomicInteger opened = new AtomicInteger();
    private final AtomicInteger closed = new AtomicInteger();

    BufferedReader open(Path file) throws IOException {
        BufferedReader reader = Files.newBufferedReader(file, Charset.defaultCharset());
        opened.incrementAndGet();
        return new CountedLogReader(reader, closed);
    }

    public int openedCount() {
        return opened.get();
    }

    public int closedCount() {
        return closed.get();
    }
}

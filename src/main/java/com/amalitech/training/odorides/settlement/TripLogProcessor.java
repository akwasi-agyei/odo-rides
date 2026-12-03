package com.amalitech.training.odorides.settlement;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

public final class TripLogProcessor implements FileProcessor {
    private final LogReaders readers;

    public TripLogProcessor(LogReaders readers) {
        this.readers = readers;
    }

    @Override
    public SettlementResult process(Path f) throws IOException, InterruptedException {
        Map<String, Long> earnings = new HashMap<>();
        long poolFareSum = 0;
        Set<String> notes = new HashSet<>();
        try (BufferedReader r = readers.open(f)) {
            String line;
            while ((line = r.readLine()) != null) {
                if (Thread.currentThread().isInterrupted()) {
                    throw new InterruptedException("File processing interrupted");
                }
                String[] p = line.split(",");
                String key = p[0];
                String id = p[1];
                String type = p[2];
                long value = Long.parseLong(p[3]);
                if (type.equals("STANDARD")) {
                    earnings.merge(key, value * 80 / 100, Long::sum);
                } else if (type.equals("POOL")) {
                    earnings.merge(key, value * 70 / 100, Long::sum);
                    poolFareSum += value;
                    notes.add("Pool trip " + id + " for " + key + ": fare " + value + ", driver share 70%");
                }
            }
        }
        return new SettlementResult(earnings, poolFareSum, notes);
    }

}

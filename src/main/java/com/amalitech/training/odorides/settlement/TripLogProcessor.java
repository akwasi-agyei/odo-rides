package com.amalitech.training.odorides.settlement;

import static com.amalitech.training.odorides.settlement.DriverShares.PERCENT_SCALE;
import static com.amalitech.training.odorides.settlement.DriverShares.POOL_DRIVER_SHARE_PCT;
import static com.amalitech.training.odorides.settlement.DriverShares.STANDARD_DRIVER_SHARE_PCT;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

public final class TripLogProcessor implements FileProcessor {
    private final LogReaders readers;

    public TripLogProcessor(LogReaders readers) {
        this.readers = readers;
    }

    @Override
    public SettlementResult process(Path file) throws IOException, InterruptedException {
        List<TripContribution> contributions = new ArrayList<>();
        try (BufferedReader reader = readers.open(file)) {
            String line;
            int lineNumber = 0;
            while ((line = reader.readLine()) != null) {
                if (Thread.currentThread().isInterrupted()) {
                    throw new InterruptedException("File processing interrupted");
                }
                contributions.add(contribution(parseTrip(line, file, ++lineNumber)));
            }
        }

        Map<String, Long> earnings = contributions.stream().collect(
                Collectors.groupingBy(TripContribution::driver,
                        Collectors.summingLong(TripContribution::payout)));
        long poolFareSum = contributions.stream().mapToLong(TripContribution::poolFare).sum();
        Set<String> notes = contributions.stream().flatMap(entry -> entry.poolNote().stream())
                .collect(Collectors.toSet());
        return new SettlementResult(earnings, poolFareSum, notes);
    }

    private static Trip parseTrip(String line, Path file, int lineNumber) throws IOException {
        String location = file + ":" + lineNumber;
        String[] fields = line.split(",", -1);
        if (fields.length != 4) {
            throw new IOException(location + ": expected 4 CSV fields, found " + fields.length);
        }
        String driver = fields[0];
        String id = fields[1];
        long fare;
        try {
            fare = Long.parseLong(fields[3]);
        } catch (NumberFormatException e) {
            throw new IOException(location + ": invalid fare '" + fields[3] + "'", e);
        }
        return switch (fields[2]) {
            case "STANDARD" -> new StandardTrip(driver, id, fare);
            case "POOL" -> new PoolTrip(driver, id, fare);
            default -> throw new IOException(location + ": unknown trip code '" + fields[2] + "'");
        };
    }

    private static TripContribution contribution(Trip trip) {
        return switch (trip) {
            case StandardTrip standard -> new TripContribution(standard.driver(),
                    standard.fare() * STANDARD_DRIVER_SHARE_PCT / PERCENT_SCALE, 0, Optional.empty());
            case PoolTrip pool -> new TripContribution(pool.driver(),
                    pool.fare() * POOL_DRIVER_SHARE_PCT / PERCENT_SCALE, pool.fare(),
                    Optional.of("Pool trip " + pool.id() + " for " + pool.driver()
                            + ": fare " + pool.fare() + ", driver share " + POOL_DRIVER_SHARE_PCT + "%"));
        };
    }

    private record TripContribution(String driver, long payout, long poolFare, Optional<String> poolNote) {}
}

package com.amalitech.training.odorides.settlement;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public final class TripLogProcessor implements FileProcessor {
    private final LogReaders readers;

    public TripLogProcessor(LogReaders readers) {
        this.readers = readers;
    }

    @Override
    public SettlementResult process(Path file) throws IOException, InterruptedException {
        List<Trip> trips = new ArrayList<>();
        try (BufferedReader reader = readers.open(file)) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (Thread.currentThread().isInterrupted()) {
                    throw new InterruptedException("File processing interrupted");
                }
                Trip trip = parseTrip(line);
                if (trip != null) {
                    trips.add(trip);
                }
            }
        }

        Map<String, Long> earnings = trips.stream().collect(
                Collectors.groupingBy(Trip::driver, Collectors.summingLong(TripLogProcessor::driverShare)));
        long poolFareSum = trips.stream().mapToLong(TripLogProcessor::poolFare).sum();
        Set<String> notes = trips.stream().flatMap(TripLogProcessor::poolNotes).collect(Collectors.toSet());
        return new SettlementResult(earnings, poolFareSum, notes);
    }

    private static Trip parseTrip(String line) {
        String[] fields = line.split(",");
        String driver = fields[0];
        String id = fields[1];
        String type = fields[2];
        long fare = Long.parseLong(fields[3]);
        return switch (type) {
            case "STANDARD" -> new StandardTrip(driver, id, fare);
            case "POOL" -> new PoolTrip(driver, id, fare);
            default -> null; // Preserve the existing behavior for unrecognized trip codes.
        };
    }

    private static long driverShare(Trip trip) {
        return switch (trip) {
            case StandardTrip standard -> standard.fare() * 80 / 100;
            case PoolTrip pool -> pool.fare() * 70 / 100;
        };
    }

    private static long poolFare(Trip trip) {
        return switch (trip) {
            case StandardTrip standard -> 0;
            case PoolTrip pool -> pool.fare();
        };
    }

    private static Stream<String> poolNotes(Trip trip) {
        return switch (trip) {
            case StandardTrip standard -> Stream.empty();
            case PoolTrip pool -> Stream.of("Pool trip " + pool.id() + " for " + pool.driver()
                    + ": fare " + pool.fare() + ", driver share 70%");
        };
    }
}

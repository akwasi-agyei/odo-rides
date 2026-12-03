package com.amalitech.training.odorides.verification;

import static com.amalitech.training.odorides.settlement.DriverShares.PERCENT_SCALE;
import static com.amalitech.training.odorides.settlement.DriverShares.POOL_DRIVER_SHARE_PCT;
import static com.amalitech.training.odorides.settlement.DriverShares.STANDARD_DRIVER_SHARE_PCT;

import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Random;
import java.util.Set;

public final class SampleDataGenerator {
    private static final int FILE_COUNT = 150;
    private static final int RECORDS_PER_FILE = 60;

    private static final long RANDOM_SEED = 42;
    private static final int MIN_FARE_PESEWAS = 1_500;
    private static final int FARE_RANGE = 6_000;

    private SampleDataGenerator() {}

    public static void generate(Path directory) throws IOException {
        Files.createDirectories(directory);
        try (DirectoryStream<Path> ds = Files.newDirectoryStream(directory, "*.log")) {
            for (Path p : ds) Files.delete(p);
        }
        Random rnd = new Random(RANDOM_SEED);
        long expectedGrand = 0, expectedScalar = 0;
        Set<String> expectedWarnings = new HashSet<>();
        for (int i = 0; i < FILE_COUNT; i++) {
            StringBuilder sb = new StringBuilder();
            int hour = i % 15 + 6;
            for (int j = 0; j < RECORDS_PER_FILE; j++) {
                String driver = String.format("DRIVER_%02d", rnd.nextInt(12) + 1);
                String trip = String.format("T%03d-%02d", i + 1, j + 1);
                long fare = MIN_FARE_PESEWAS + rnd.nextInt(FARE_RANGE);
                if (rnd.nextInt(14) == 0) {
                    sb.append(driver).append(',').append(trip).append(",POOL,").append(fare).append('\n');
                    expectedGrand += fare * POOL_DRIVER_SHARE_PCT / PERCENT_SCALE;
                    expectedScalar += fare;
                    expectedWarnings.add("Pool trip " + trip + " for " + driver + ": fare " + fare + ", driver share " + POOL_DRIVER_SHARE_PCT + "%");
                } else {
                    sb.append(driver).append(',').append(trip).append(",STANDARD,").append(fare).append('\n');
                    expectedGrand += fare * STANDARD_DRIVER_SHARE_PCT / PERCENT_SCALE;
                }
            }
            Files.writeString(directory.resolve(String.format("trips_%03d_h%02d.log", i + 1, hour)), sb.toString());
        }
        Files.writeString(directory.resolve("EXPECTED.txt"),
                expectedGrand + "," + expectedScalar + "," + expectedWarnings.size() + "\n");
        System.out.println("Generated " + FILE_COUNT + " files. Expected: grand total " + expectedGrand
                + ", pool fares " + expectedScalar + ", " + expectedWarnings.size() + " pool settlement notes.");
    }

}

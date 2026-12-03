package com.amalitech.training.odorides.verification;

import static com.amalitech.training.odorides.settlement.DriverShares.PERCENT_SCALE;
import static com.amalitech.training.odorides.settlement.DriverShares.POOL_DRIVER_SHARE_PCT;
import static com.amalitech.training.odorides.settlement.DriverShares.STANDARD_DRIVER_SHARE_PCT;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

final class SequentialPayoutReference {
    private SequentialPayoutReference() {}

    static Map<String, Long> calculate(List<Path> files) throws IOException {
        Map<String, Long> payouts = new TreeMap<>();
        for (Path file : files) {
            try (BufferedReader reader = Files.newBufferedReader(file, Charset.defaultCharset())) {
                String line;
                int lineNumber = 0;
                while ((line = reader.readLine()) != null) {
                    String location = file + ":" + ++lineNumber;
                    String[] fields = line.split(",", -1);
                    if (fields.length != 4) {
                        throw new IOException(location + ": expected 4 CSV fields, found " + fields.length);
                    }
                    long fare;
                    try {
                        fare = Long.parseLong(fields[3]);
                    } catch (NumberFormatException e) {
                        throw new IOException(location + ": invalid fare '" + fields[3] + "'", e);
                    }
                    switch (fields[2]) {
                        case "STANDARD" -> payouts.merge(fields[0], fare * STANDARD_DRIVER_SHARE_PCT / PERCENT_SCALE, Long::sum);
                        case "POOL" -> payouts.merge(fields[0], fare * POOL_DRIVER_SHARE_PCT / PERCENT_SCALE, Long::sum);
                        default -> throw new IOException(location + ": unknown trip code '" + fields[2] + "'");
                    }
                }
            }
        }
        return payouts;
    }
}

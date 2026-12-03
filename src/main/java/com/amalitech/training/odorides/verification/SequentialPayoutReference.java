package com.amalitech.training.odorides.verification;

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
                while ((line = reader.readLine()) != null) {
                    String[] fields = line.split(",");
                    long fare = Long.parseLong(fields[3]);
                    switch (fields[2]) {
                        case "STANDARD" -> payouts.merge(fields[0], fare * 80 / 100, Long::sum);
                        case "POOL" -> payouts.merge(fields[0], fare * 70 / 100, Long::sum);
                    }
                }
            }
        }
        return payouts;
    }
}

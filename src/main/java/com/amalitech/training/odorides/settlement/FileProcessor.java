package com.amalitech.training.odorides.settlement;

import java.io.IOException;
import java.nio.file.Path;

@FunctionalInterface
public interface FileProcessor {
    SettlementResult process(Path file) throws IOException, InterruptedException;
}

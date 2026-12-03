package com.amalitech.training.odorides.settlement;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

public final class SettlementService {
    private final FileProcessor processor;

    public SettlementService(FileProcessor processor) {
        this.processor = processor;
    }

    public SettlementResult settle(List<Path> files, int threads)
            throws FileTaskException, InterruptedException, TimeoutException {
        Map<String, Long> totals = new HashMap<>();
        Set<String> notes = new HashSet<>();
        long poolFares = 0;
        List<Future<SettlementResult>> tasks = new ArrayList<>(files.size());
        try (ExecutorService pool = Executors.newFixedThreadPool(threads)) {
            long deadline = System.nanoTime() + TimeUnit.MINUTES.toNanos(1);
            try {
                for (Path file : files) {
                    tasks.add(pool.submit(() -> processor.process(file)));
                }
                for (int i = 0; i < tasks.size(); i++) {
                    Path file = files.get(i);
                    try {
                        SettlementResult result = tasks.get(i).get(
                                deadline - System.nanoTime(), TimeUnit.NANOSECONDS);
                        result.earnings().forEach((driver, amount) -> totals.merge(driver, amount, Long::sum));
                        poolFares += result.poolFareSum();
                        notes.addAll(result.notes());
                    } catch (ExecutionException e) {
                        throw new FileTaskException(file, e.getCause());
                    } catch (TimeoutException e) {
                        throw new TimeoutException("Settlement timed out waiting for " + file);
                    }
                }
            } catch (FileTaskException | InterruptedException | TimeoutException | RuntimeException e) {
                tasks.forEach(task -> task.cancel(true));
                throw e;
            }
        }
        return new SettlementResult(totals, poolFares, notes);
    }
}

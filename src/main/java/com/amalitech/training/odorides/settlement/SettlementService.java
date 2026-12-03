package com.amalitech.training.odorides.settlement;

import java.nio.file.Path;
import java.time.Duration;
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
    private final long timeoutNanos;

    public SettlementService(FileProcessor processor, Duration timeout) {
        this.processor = processor;
        this.timeoutNanos = timeout.toNanos();
        if (timeoutNanos <= 0) {
            throw new IllegalArgumentException("Settlement timeout must be positive");
        }
    }

    public SettlementResult settle(List<Path> files, int threads)
            throws FileTaskException, InterruptedException, TimeoutException {
        Map<String, Long> totals = new HashMap<>();
        Set<String> notes = new HashSet<>();
        long poolFares = 0;
        List<FileTask> tasks = new ArrayList<>(files.size());
        try (ExecutorService pool = Executors.newFixedThreadPool(threads)) {
            long deadline = System.nanoTime() + timeoutNanos;
            try {
                for (Path file : files) {
                    tasks.add(new FileTask(file, pool.submit(() -> processor.process(file))));
                }
                for (FileTask task : tasks) {
                    try {
                        long remainingNanos = deadline - System.nanoTime();
                        if (remainingNanos <= 0) {
                            throw new TimeoutException("Settlement deadline elapsed");
                        }
                        SettlementResult result = task.result().get(remainingNanos, TimeUnit.NANOSECONDS);
                        result.earnings().forEach((driver, amount) -> totals.merge(driver, amount, Long::sum));
                        poolFares += result.poolFareSum();
                        notes.addAll(result.notes());
                    } catch (ExecutionException e) {
                        throw new FileTaskException(task.file(), e.getCause());
                    } catch (TimeoutException e) {
                        TimeoutException timeout = new TimeoutException("Settlement deadline exceeded for " + task.file());
                        timeout.initCause(e);
                        throw timeout;
                    }
                }
            } catch (FileTaskException | InterruptedException | TimeoutException | RuntimeException e) {
                tasks.forEach(task -> task.result().cancel(true));
                throw e;
            }
        }
        return new SettlementResult(totals, poolFares, notes);
    }
    private record FileTask(Path file, Future<SettlementResult> result) {}
}

import com.amalitech.training.odorides.cli.SettlementReport;
import com.amalitech.training.odorides.settlement.LogReaders;
import com.amalitech.training.odorides.settlement.SettlementService;
import com.amalitech.training.odorides.settlement.TripLogFiles;
import com.amalitech.training.odorides.settlement.TripLogProcessor;
import com.amalitech.training.odorides.verification.SampleDataGenerator;
import com.amalitech.training.odorides.verification.StressHarness;
import java.nio.file.Path;
import java.time.Duration;

public final class BatchTally {
    private static final Path DATA = Path.of("data");

    private static final int DEFAULT_REPORT_THREADS = 8;
    private static final int DEFAULT_STRESS_THREADS = 16;
    private static final int DEFAULT_STRESS_RUNS = 200;
    private static final Duration SETTLEMENT_TIMEOUT = Duration.ofMinutes(1);

    private BatchTally() {}

    public static void main(String[] args) throws Exception {
        String command = args.length > 0 ? args[0] : "run";
        LogReaders readers = new LogReaders();
        SettlementService settlement = new SettlementService(new TripLogProcessor(readers), SETTLEMENT_TIMEOUT);
        switch (command) {
            case "generate" -> SampleDataGenerator.generate(DATA);
            case "stress" -> new StressHarness(settlement, readers, System.out).run(
                    DATA, args.length > 1 ? Integer.parseInt(args[1]) : DEFAULT_STRESS_RUNS,
                    args.length > 2 ? Integer.parseInt(args[2]) : DEFAULT_STRESS_THREADS);
            default -> SettlementReport.print(settlement.settle(TripLogFiles.list(DATA),
                    args.length > 1 ? Integer.parseInt(args[1]) : DEFAULT_REPORT_THREADS), System.out);
        }
    }
}

import com.amalitech.training.odorides.cli.SettlementReport;
import com.amalitech.training.odorides.settlement.LogReaders;
import com.amalitech.training.odorides.settlement.SettlementService;
import com.amalitech.training.odorides.settlement.TripLogFiles;
import com.amalitech.training.odorides.settlement.TripLogProcessor;
import com.amalitech.training.odorides.verification.SampleDataGenerator;
import com.amalitech.training.odorides.verification.StressHarness;
import java.nio.file.Path;

public final class BatchTally {
    private static final Path DATA = Path.of("data");

    private BatchTally() {}

    public static void main(String[] args) throws Exception {
        String command = args.length > 0 ? args[0] : "run";
        LogReaders readers = new LogReaders();
        SettlementService settlement = new SettlementService(new TripLogProcessor(readers));
        switch (command) {
            case "generate" -> SampleDataGenerator.generate(DATA);
            case "stress" -> new StressHarness(settlement, readers).run(
                    DATA, args.length > 1 ? Integer.parseInt(args[1]) : 200,
                    args.length > 2 ? Integer.parseInt(args[2]) : 16);
            default -> SettlementReport.print(settlement.settle(TripLogFiles.list(DATA), 8));
        }
    }
}

# Odo Rides: Daily Driver Settlement

Odo Rides reads the day's trip logs and reports earnings per driver, total pool fares and distinct pool notes, and total payouts in pesewas. The settlement processes files concurrently and publishes a report after every file succeeds. Invalid records identify their file and line.

## Build and run

Use JDK 21 and Maven. Run these commands from the repository root with the bundled logs in `data/`.

```bash
mvn verify
java -cp target/classes BatchTally run
java -cp target/classes BatchTally stress
java -cp target/classes BatchTally stress 500 8
```

`mvn verify` compiles the project and runs the JUnit tests. GitHub Actions runs the same Maven verification on pushes and pull requests. The application has no external runtime dependencies.

The normal report uses 8 workers by default. Pass a thread count after `run` to override it. Stress mode defaults to 200 runs on 16 threads and accepts the run count followed by the thread count. It checks each driver's payout against a sequential calculation, checks batch totals against `data/EXPECTED.txt`, and reports how many settlement readers opened and closed.

To regenerate the sample dataset, run `java -cp target/classes BatchTally generate`. This replaces the logs and expected totals under `data/`.

## Lab evidence

- [Starter diagnosis and stress evidence](DIAGNOSIS.md)
- [Final design and verification](DESIGN.md)

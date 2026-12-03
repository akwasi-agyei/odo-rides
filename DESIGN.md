# Design choices

A day's settlement is built from independent file results. Each worker calculates what its file contributes, and one coordinator combines those contributions before finance sees a report. This keeps file processing concurrent while giving each mutable tally a single owner.

## Aggregate within each file

`TripLogProcessor` parses each row into an immutable trip record and maps it to a contribution with payout, pool fare, and optional note. Sequential stream pipelines group earnings by driver, sum full pool fares, and collect pool notes into a set. The earnings collector applies the percentage and rounds in integer pesewas for each trip before adding it to a driver's balance. The coordinator sums file subtotals and unions note sets by full note text. Two identical pool records still contribute two payouts and two fares, while their note appears once.

A concurrent map, atomic fare counter, and concurrent set could protect the shared tallies, but would require coordination on individual records. File-local collectors keep that work within each task. The contribution list takes memory proportional to the records in an active file, in exchange for straightforward pipelines over the same calculated contributions. `SettlementResult` takes immutable snapshots of the earnings map and note set with `Map.copyOf` and `Set.copyOf`. A final reference by itself would still allow changes to the collection it points to. The report sorts driver keys with a `TreeMap`, so presentation order is independent of task completion order.

## Publish only a complete settlement

`SettlementService` submits one task per file to a fixed-size executor and keeps the futures in the same order as the paths. Pairing each future with its path and retrieving it within a shared, constructor-supplied batch deadline gives the coordinator both a result to merge and a path to report if the task fails. Waiting for an executor to stop would leave task success unchecked. A task failure, timeout, or interruption cancels outstanding futures, and try-with-resources closes the executor. The CLI prints only after the service returns a complete result.

Each file task exclusively owns its reader and closes it with try-with-resources on successful and exceptional exits. This also preserves the original processing exception if closing fails. Reader counts use atomics because opens and closes are recorded across workers, while the settlement tallies have a single owner.

## Keep settlement rules at the file boundary

`BatchTally` wires up the commands, `SettlementReport` formats the result, and `SettlementService` depends on the `FileProcessor` interface. Keeping CSV parsing out of the coordinator lets the same concurrency and merge logic work with any processor that returns a `SettlementResult`. That seam also let the stress verification inject an incorrect payout without modifying the production processor.

`Trip` seals the set of supported variants. A single exhaustive switch maps each immutable `StandardTrip` or `PoolTrip` to its full contribution. Grouping the rules in one case makes it possible to review the payout and pool treatment together. Adding `DeliveryTrip` to the permitted types requires a new case that sets the delivery payout and explicitly chooses its pool-fare and note treatment. In a scratch copy, adding a permitted `DeliveryTrip` without adding its contribution caused JDK 21 to reject the switch as non-exhaustive.

The CSV type code is still a string, so the parser rejects unsupported codes with the file and line. Before enabling delivery logs, add the parser mapping and cover the delivery payout, pool fare, and note outcomes in a fixture. Update the sample generator and independent payout reference to cover the new business rule. The parser check catches a missing mapping, and the sealed switch catches a missing settlement case.

## Check whose payout is correct

The stress harness validates the fixture and computes expected payouts in a separate sequential CSV pass before starting the workers. It shares named percentage constants with settlement, while calculating payouts independently of the production parser and collector. It compares the entire driver map on each successful run. It also checks the bundled grand total, pool fares, and note count and reports the settlement reader counts. A temporary fixture changed payouts of 80 and 70 pesewas to 81 and 69. The harness flagged the run even though the grand total, pool fares, and note count still matched. This catches the kind of error that lets a finance total reconcile while individual drivers are paid incorrectly.

## Verification

On JDK 21, the normal report matched an independent calculation for all 12 drivers in sorted order. It reported 31,961,066 pesewas in payouts, 2,916,834 pesewas in pool fares, and 662 distinct pool notes. The JUnit fixtures reproduce per-trip rounding, cross-file note deduplication, malformed and unsupported input, a timeout with its cause, and offsetting driver payout errors. Run them with `mvn verify`.

| Configuration | Trials | Starter wrong | Final correct | Final wrong | Final failed file task runs | Final readers opened / closed |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| 200 runs, 16 threads | 3 | 600 | 600 | 0 | 0 | 90,000 / 90,000 |
| 500 runs, 8 threads | 3 | 1,500 | 1,500 | 0 | 0 | 225,000 / 225,000 |
| 200 runs, 1 thread | 1 | — | 200 | 0 | 0 | 30,000 / 30,000 |

Each final trial ran in a fresh JVM against the original 150-file dataset. The starter reported zero reader closes across both baseline configurations. [Starter diagnosis and stress evidence](DIAGNOSIS.md#stress-harness)

After the input and timeout changes, Maven verification passed all nine JUnit tests on JDK 21. Both baseline stress commands passed again with 200 and 500 correct runs and balanced reader counts of 30,000 and 75,000 respectively. Sample generation reproduced the bundled dataset byte for byte.

# Design choices

A day's settlement is built from independent file results. Each worker calculates what its file contributes, and one coordinator combines those contributions before finance sees a report. This keeps file processing concurrent while giving each mutable tally a single owner.

## Aggregate within each file

`TripLogProcessor` reads one file into a list of immutable trip records. Sequential stream pipelines group earnings by driver, sum full pool fares, and collect pool notes into a set. The earnings collector applies the percentage and rounds in integer pesewas for each trip before adding it to a driver's balance. The coordinator sums file subtotals and unions note sets by full note text. Two identical pool records still contribute two payouts and two fares, while their note appears once.

A concurrent map, atomic fare counter, and concurrent set could protect the shared tallies, but would require coordination on individual records. File-local collectors keep that work within each task. The typed list takes memory proportional to the records in an active file, in exchange for straightforward pipelines over the same parsed data. `SettlementResult` takes immutable snapshots of the earnings map and note set with `Map.copyOf` and `Set.copyOf`. A final reference by itself would still allow changes to the collection it points to. The report sorts driver keys with a `TreeMap`, so presentation order is independent of task completion order.

## Publish only a complete settlement

`SettlementService` submits one task per file to a fixed-size executor and keeps the futures in the same order as the paths. Retrieving each future within a shared batch deadline gives the coordinator both a result to merge and a path to report if the task fails. Waiting for an executor to stop would leave task success unchecked. A task failure, timeout, or interruption cancels outstanding futures, and try-with-resources closes the executor. The CLI prints only after the service returns a complete result.

The file processor owns its reader and closes it with try-with-resources on successful and exceptional exits. This also preserves the original processing exception if closing fails. Reader counts use atomics because opens and closes are recorded across workers, while the settlement tallies have a single owner.

## Keep settlement rules at the file boundary

`BatchTally` wires up the commands, `SettlementReport` formats the result, and `SettlementService` depends on the `FileProcessor` interface. Keeping CSV parsing out of the coordinator lets the same concurrency and merge logic work with any processor that returns a `SettlementResult`. That seam also let the stress verification inject an incorrect payout without modifying the production processor.

`Trip` seals the set of supported variants. `StandardTrip` and `PoolTrip` are immutable records, and the payout, pool-fare, and pool-note switches name both variants explicitly. A string-based branch or a switch with a catch-all could silently pass a new trip through with missing earnings or reporting. In a scratch copy, adding `DeliveryTrip` to the permitted types caused JDK 21 to reject all three switches. Those errors identify where to decide the delivery payout and rounding rules, whether a delivery contributes to pool fares, and whether it produces a pool note.

The CSV boundary needs a separate check because the input type code is a string. The current parser skips unrecognized codes. Before enabling delivery logs, add the delivery code and parser case, and make unsupported codes fail with file context so a missing mapping blocks the settlement. Add delivery rows and expected outcomes to the fixtures and sample generator, and extend the independent payout reference to cover the new business rule. A delivery fixture should check the driver's payout and both pool metrics. The sealed switches enforce coverage once the row is a typed trip, and the input checks cover the path that gets it there.

## Check whose payout is correct

The stress harness computes expected payouts in a separate sequential CSV pass and compares the entire driver map on each successful run. It also checks the bundled grand total, pool fares, and note count and reports the settlement reader counts. A temporary fixture changed payouts of 80 and 70 pesewas to 81 and 69. The harness flagged the run even though the grand total, pool fares, and note count still matched. This catches the kind of error that lets a finance total reconcile while individual drivers are paid incorrectly.

## Verification

On JDK 21, the normal report matched an independent calculation for all 12 drivers in sorted order. It reported 31,961,066 pesewas in payouts, 2,916,834 pesewas in pool fares, and 662 distinct pool notes. A two-file fixture checked both trip variants, per-trip rounding, and cross-file note deduplication. A malformed fare surfaced as a failed file task with its path and balanced reader counts.

| Configuration | Trials | Starter wrong | Final correct | Final wrong | Final failed file task runs | Final readers opened / closed |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| 200 runs, 16 threads | 3 | 600 | 600 | 0 | 0 | 90,000 / 90,000 |
| 500 runs, 8 threads | 3 | 1,500 | 1,500 | 0 | 0 | 225,000 / 225,000 |
| 200 runs, 1 thread | 1 | — | 200 | 0 | 0 | 30,000 / 30,000 |

Each final trial ran in a fresh JVM against the original 150-file dataset. The starter reported zero reader closes across both baseline configurations. [Starter diagnosis and stress evidence](DIAGNOSIS.md#stress-harness)

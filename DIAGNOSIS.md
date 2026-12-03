# Starter settlement diagnosis

The normal report printed 25,522,763 pesewas in driver payouts against an expected 31,961,066, a shortfall of 6,438,303 pesewas. Worker stack traces showed `ConcurrentModificationException` in `addWarning`. Across six stress invocations, all 2,100 runs produced incorrect results. The harness reported worker crashes in 525 runs and zero reader closes across all six invocations. The varying crash counts and totals show that the symptoms depend on thread scheduling.

## Starter baseline

These results were captured in IntelliJ before any Java changes. The reference values in `data/EXPECTED.txt` are 31,961,066 pesewas paid to drivers, 2,916,834 pesewas in pool fares, and 662 distinct pool settlement notes.

### Normal report

Command: `java -cp target/classes BatchTally run`

| Metric | Expected | Reported |
| --- | ---: | ---: |
| Total paid to drivers (pesewas) | 31,961,066 | 25,522,763 |
| Pool fares collected (pesewas) | 2,916,834 | 2,379,248 |
| Pool settlement notes | 662 | 485 |

The captured output shows 47 distinct workers throwing `ConcurrentModificationException`. A representative stack trace passed through `ArrayList$Itr.next`, `BatchTally.addWarning` (line 63), and `BatchTally.processFile` (line 53). These method names and line numbers refer to the starter snapshot. The job still printed a settlement report.

### Stress harness

Commands were run with `java -cp target/classes`.

| Arguments | Trial | Runs | Threads | Wrong | Runs with worker crashes | Correct | Reader opens reported | Reader closes reported |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| `BatchTally stress` | 1 | 200 | 16 | 200 | 48 | 0 | 30,000 | 0 |
| `BatchTally stress` | 2 | 200 | 16 | 200 | 59 | 0 | 30,000 | 0 |
| `BatchTally stress` | 3 | 200 | 16 | 200 | 52 | 0 | 30,000 | 0 |
| `BatchTally stress 500 8` | 1 | 500 | 8 | 500 | 123 | 0 | 75,000 | 0 |
| `BatchTally stress 500 8` | 2 | 500 | 8 | 500 | 128 | 0 | 75,000 | 0 |
| `BatchTally stress 500 8` | 3 | 500 | 8 | 500 | 115 | 0 | 75,000 | 0 |

Examples from the harness show that a settlement can finish without a reported crash and still produce incorrect payouts. For example, run 3 in the 16-thread configuration got the pool fares exactly right, but reported 135,343 pesewas less in driver payouts and 89 fewer notes than expected.

| Configuration | Run | Driver payouts | Pool fares | Notes | Worker crash reported |
| --- | ---: | ---: | ---: | ---: | --- |
| 200 runs, 16 threads | 0 | 20,598,534 | 1,912,919 | 343 | Yes |
| 200 runs, 16 threads | 3 | 31,825,723 | 2,916,834 | 573 | No |
| 500 runs, 8 threads | 0 | 21,174,216 | 1,941,080 | 362 | Yes |
| 500 runs, 8 threads | 4 | 31,637,073 | 2,908,663 | 520 | No |

## Defects and business risk

1. **Lost driver earnings updates.** In `processFile`, workers share a `HashMap` and update each driver's balance with a separate read and write. If two workers read the same balance before either writes, the later write overwrites the earlier trip's earnings. Concurrent inserts can also interfere with the map's internal state. The `final` reference keeps pointing to the same mutable map. The outcome depends on which trips for the same driver overlap and how the workers are scheduled. The 16-thread trial's run 3 reported a payout shortfall even though the harness recorded no worker crash. Finance can act on a plausible report and underpay drivers.

2. **Lost pool fare increments.** The shared `poolFares` field is updated with a read, an addition, and a write. If two workers read the same starting value, one fare can disappear when the later write replaces the earlier one. The sum can be correct when those updates happen in sequence, as in the 16-thread trial's run 3. The 8-thread trial's run 4 showed a pool shortfall with no reported worker crash. An incorrect pool total makes it harder for finance to reconcile fares collected.

3. **Concurrent changes to pool settlement notes.** In `addWarning`, a worker scans the shared `ArrayList` and then appends a note. An append from another worker during that scan can trigger `ConcurrentModificationException`, abandoning the rest of the file. Overlapping appends can also lose notes, and two workers checking for the same note can both conclude it is absent and add it. The outcome depends on where the scans and appends overlap. The normal report captured the iterator exception, and the 16-thread trial's run 3 had only 573 of 662 notes with no reported crash. Missing or duplicate notes weaken the pool settlement record, and an abandoned file can leave trips unpaid.

4. **Incomplete settlement can be reported.** The coordinator submits tasks with `execute` and has no task result to check. A failed task can leave partial totals behind, and `processFile` prints I/O errors without propagating them. The coordinator also ignores the boolean from `awaitTermination` and can proceed while workers are still running if the deadline expires. The normal run demonstrated reporting after worker failures. Read errors and timeouts are additional paths identified from the code whose effects depend on input availability and workload. Finance can treat an incomplete batch as ready for payment.

5. **Trip log readers lack deterministic cleanup.** `processFile` never closes successfully opened readers on either the normal or exceptional path. Every stress invocation reported zero closes. The open counter increments before reader construction, so it records attempts. The cleanup defect exists on every path where a reader opens. The point at which it disrupts processing depends on file volume, runtime cleanup, and available file descriptors. If the process runs out of descriptors, further trip files can go unread and settlement can be delayed or incomplete.

**Highest business risk.** Silent underpayment from lost driver earnings updates is the most dangerous defect for Odo Rides. A plausible report can pass a spot check and become the basis for actual payouts. Drivers can then be paid incorrectly before finance knows it needs to intervene.

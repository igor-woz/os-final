# OS Final: Chapters 5–9 in Java

Every algorithm from the CUS1163 slides for Chapters 5, 6, 8 and 9, plus the Chapter 7 classic problems from the textbook. Run it from one interactive menu.

## Requirements

Java 17 or newer (`java -version` to check).

## Compile and run

From inside the `os-final` folder:

```
javac -d out Main.java common/*.java ch5/*.java ch6/*.java ch7/*.java ch8/*.java ch9/*.java
java -cp out Main
```

The same commands work in Windows PowerShell and Command Prompt. In an IDE (IntelliJ, Eclipse, VS Code), open the `os-final` folder as the project/source root and run `Main`.

## Using the menu

- Pick a chapter, then an algorithm.
- Every prompt shows a default in `[brackets]`; press **Enter** to accept it.
- Each demo first asks whether to use the **slide example**; answer `n` to type your own input.
- Processes are entered one per line as `arrival burst` or `arrival burst priority`.
- Matrices (Banker's, detection) are entered one row per line, numbers separated by spaces.
- Graphs (Chapter 8) use `T1 -> R1` (request), `R1 -> T1` (assignment), `T1 .> R1` (claim).
- Addresses (Chapter 9) can be decimal or hex, e.g. `0x1F`.
- 0 goes back; 0 on the main menu quits.

Demos that deadlock on purpose are stopped by a watchdog after about 2 seconds, which then explains the deadlock.

## Where things are

| Folder | Contents |
| --- | --- |
| `common` | Process, GanttChart, TablePrinter, TraceLog, MemoryMap, Block, Watchdog, Bars, Input |
| `ch5` | Scheduler (tick-by-tick simulator), FCFS, SJF, SRTF, RoundRobin, PriorityScheduler, PriorityRR, MultilevelQueue, MLFQ, RealTime (RM, EDF), StrideScheduler, BurstPredictor, Evaluation |
| `ch6` | Locks (strict alternation, Peterson, test_and_set, compare_and_swap, bounded-waiting CAS, mutex), CSHarness, BusySemaphore, BlockingSemaphore, Monitor, ResourceAllocator, RaceDemos, InterruptSim, BarrierExperiment, AtomicCounterDemo, Liveness |
| `ch7` | BoundedBuffer, ReadersWriters, DiningPhilosophers (versions A–D) |
| `ch8` | RAG (cycles, wait-for graph, avoidance), Banker, Detection (+ recovery), LockDemos (deadlock, lock ordering), Vec |
| `ch9` | Relocation (base/limit, binding), HoleAllocator (first/best/worst fit, compaction, 50% rule), Paging (translation, protection, shared pages, fragmentation), TLBSim, PageTables (two-level, hashed, inverted, swapping), Bits |

## Slide answers the program reproduces

| Demo | Expected |
| --- | --- |
| FCFS 24, 3, 3 | average wait 17 (reversed order: 3) |
| SJF 6, 8, 7, 3 | average wait 7 |
| SRTF (arrivals 0–3, bursts 8, 4, 9, 5) | 6.5 (SJF on same input 7.75) |
| RR quantum sweep 6, 3, 1, 7 | 11, 11.5, 10.75, 11.5, 12.25, 10.5, 10.5 |
| Priority 10, 1, 2, 1, 5 | average wait 8.2 |
| Exponential averaging | 8, 6, 6, 5 |
| Rate Monotonic (50, 25), (80, 35) | U = 93.75%, P2 misses at t = 80 |
| EDF same tasks | all deadlines met |
| Stride A 50, B 15, C 20 | A B C A A C A B A A C A B A C A A A B C; 50/15/20 after 85 |
| Deterministic modeling 10, 29, 3, 7, 12 | FCFS 28, SJF 13, RR(10) 23 |
| Banker T1 requests (1,0,2) | granted, safe <T1, T3, T4, T0, T2> |
| Banker T4 (3,3,0) then T0 (0,2,0) | wait (not available), then denied (unsafe) |
| Detection after T2 asks for one more C | T1, T2, T3, T4 deadlocked |
| Paging m = 4, n = 2, table 5 6 1 2 | logical 13 -> physical 9 |
| Internal fragmentation 72,766 B, 2 KB pages | 962 bytes |
| EAT 80% / 99%, 10 ns memory | 12 ns / 10.1 ns |
| Swap 100 MB at 50 MB/s | 4,000 ms |

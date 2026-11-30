# Data Processing System — Java & Go

Worker threads take tasks from a shared queue, process them with a simulated delay, and save results to a shared list and an output file.

- 4 workers, 20 tasks. Each task computes the sum of squares 1..n after a 100–300 ms delay
- Every 7th task has invalid (negative) data, so error handling shows up in the output
- Each run prints a summary confirming no missing or duplicate tasks
- Logs show when each worker starts, completes a task, hits an error, and finishes

| | Java | Go |
|---|---|---|
| Shared queue | `TaskQueue` with `ReentrantLock` + `Condition` | `TaskQueue` backed by a buffered channel |
| Workers | `ExecutorService` fixed thread pool | goroutines + `sync.WaitGroup` |
| Shared results | `synchronized` methods | `sync.Mutex` |
| Errors | try-catch (`InterruptedException`, `IOException`, custom `QueueEmptyException`) | returned `error` values, `defer` for cleanup, `recover` for panics |
| Termination | `close()` + `shutdown()` + `awaitTermination()` | `Close()` closes the channel + `wg.Wait()` |

## Run

Requires Java 17+ and Go 1.21+. Run these commands from the `assignment_6` folder.

**Java**
```bash
cd java
javac DataProcessor.java
java DataProcessor
```

**Go**
```bash
cd go
go run .
```

Results are written to `results_java.txt` / `results_go.txt` in the folder you run from.

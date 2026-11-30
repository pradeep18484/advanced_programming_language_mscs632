import java.io.BufferedWriter;
import java.io.Closeable;
import java.io.FileWriter;
import java.io.IOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.locks.Condition;
import java.util.concurrent.locks.ReentrantLock;
import java.util.logging.Logger;

/**
 * Multi-threaded Data Processing System (Java).
 * Worker threads take tasks from a shared queue, process them, and save results
 * to a shared list and an output file.
 * Run: javac DataProcessor.java && java DataProcessor
 */
public class DataProcessor {
    static final int NUM_WORKERS = 4;
    static final int NUM_TASKS = 20;
    static final String OUTPUT_FILE = "results_java.txt";

    // Log format: time, level, message (must be set before the Logger is created)
    static {
        System.setProperty("java.util.logging.SimpleFormatter.format", "%1$tT.%1$tL %4$-7s %5$s%n");
    }
    static final Logger log = Logger.getLogger("DataProcessor");

    record Task(int id, int value) {}

    record Result(int taskId, String worker, int input, long output) {}

    /** Thrown by getTask() when the queue is closed and no tasks are left. */
    static class QueueEmptyException extends Exception {
        private static final long serialVersionUID = 1L;

        QueueEmptyException() { super("Queue is empty and closed"); }
    }

    // ---------- Shared task queue ----------

    /**
     * Shared queue guarded by a ReentrantLock. Workers wait on a Condition while
     * the queue is empty, so they never spin or miss a task.
     */
    static class TaskQueue {
        private final Deque<Task> tasks = new ArrayDeque<>();
        private final ReentrantLock lock = new ReentrantLock();
        private final Condition notEmpty = lock.newCondition();
        private boolean closed = false;

        void addTask(Task task) {
            lock.lock();
            try {
                if (closed) throw new IllegalStateException("Queue is closed");
                tasks.addLast(task);
                notEmpty.signal();
            } finally {
                lock.unlock(); // always released, so no thread can deadlock on it
            }
        }

        Task getTask() throws InterruptedException, QueueEmptyException {
            lock.lock();
            try {
                while (tasks.isEmpty()) {
                    if (closed) throw new QueueEmptyException();
                    notEmpty.await(); // releases the lock while waiting
                }
                return tasks.removeFirst();
            } finally {
                lock.unlock();
            }
        }

        /** Signals that no more tasks will be added and wakes all waiting workers. */
        void close() {
            lock.lock();
            try {
                closed = true;
                notEmpty.signalAll();
            } finally {
                lock.unlock();
            }
        }
    }

    // ---------- Shared results ----------

    /** Results list and output file, both written under the same lock. */
    static class ResultStore implements Closeable {
        private final List<Result> results = new ArrayList<>();
        private final List<Integer> failedTaskIds = new ArrayList<>();
        private final BufferedWriter out; // null if the file could not be opened

        ResultStore(String path) {
            BufferedWriter writer = null;
            try {
                writer = new BufferedWriter(new FileWriter(path));
            } catch (IOException e) {
                log.severe("Could not open " + path + ", keeping results in memory only: " + e.getMessage());
            }
            out = writer;
        }

        synchronized void addResult(Result r) {
            results.add(r);
            write(String.format("task=%d worker=%s input=%d output=%d", r.taskId(), r.worker(), r.input(), r.output()));
        }

        synchronized void addFailure(int taskId, String reason) {
            failedTaskIds.add(taskId);
            write("task=" + taskId + " FAILED: " + reason);
        }

        private void write(String line) {
            if (out == null) return;
            try {
                out.write(line);
                out.newLine();
            } catch (IOException e) {
                log.severe("Error writing to output file: " + e.getMessage());
            }
        }

        synchronized List<Result> results() { return new ArrayList<>(results); }

        synchronized List<Integer> failedTaskIds() { return new ArrayList<>(failedTaskIds); }

        @Override
        public void close() throws IOException {
            if (out != null) out.close();
        }
    }

    // ---------- Worker ----------

    /** Simulates computational work: waits 100-300 ms, then returns the sum of squares 1..value. */
    static long process(Task task) throws InterruptedException {
        if (task.value() < 0) throw new IllegalArgumentException("negative input " + task.value());
        Thread.sleep(ThreadLocalRandom.current().nextInt(100, 300));
        long sum = 0;
        for (int i = 1; i <= task.value(); i++) sum += (long) i * i;
        return sum;
    }

    static void worker(TaskQueue queue, ResultStore store) {
        String name = Thread.currentThread().getName();
        log.info(name + " started");
        int completed = 0;
        while (true) {
            Task task;
            try {
                task = queue.getTask();
            } catch (QueueEmptyException e) {
                break; // normal shutdown: no tasks left
            } catch (InterruptedException e) {
                log.warning(name + " interrupted while waiting, stopping");
                Thread.currentThread().interrupt();
                break;
            }

            try {
                long output = process(task);
                store.addResult(new Result(task.id(), name, task.value(), output));
                completed++;
                log.info(name + " completed task " + task.id());
            } catch (IllegalArgumentException e) {
                store.addFailure(task.id(), e.getMessage());
                log.warning(name + " error on task " + task.id() + ": " + e.getMessage());
            } catch (InterruptedException e) {
                store.addFailure(task.id(), "interrupted");
                log.warning(name + " interrupted during task " + task.id() + ", stopping");
                Thread.currentThread().interrupt();
                break;
            }
        }
        log.info(name + " finished (" + completed + " tasks completed)");
    }

    // ---------- Main ----------

    public static void main(String[] args) {
        TaskQueue queue = new TaskQueue();
        AtomicInteger threadCount = new AtomicInteger();

        try (ResultStore store = new ResultStore(OUTPUT_FILE)) {
            ExecutorService pool = Executors.newFixedThreadPool(NUM_WORKERS,
                    r -> new Thread(r, "Worker-" + threadCount.incrementAndGet()));
            for (int i = 0; i < NUM_WORKERS; i++) pool.submit(() -> worker(queue, store));

            // Producer: every 7th task has invalid (negative) data to show error handling.
            for (int i = 1; i <= NUM_TASKS; i++) queue.addTask(new Task(i, i % 7 == 0 ? -i : i * 5));
            queue.close();
            log.info("Main added " + NUM_TASKS + " tasks and closed the queue");

            // Safe termination: wait for workers to finish, force-stop only on timeout.
            pool.shutdown();
            try {
                if (!pool.awaitTermination(30, TimeUnit.SECONDS)) {
                    log.severe("Workers did not finish in time, forcing shutdown");
                    pool.shutdownNow();
                }
            } catch (InterruptedException e) {
                pool.shutdownNow();
                Thread.currentThread().interrupt();
            }

            printSummary(store.results(), store.failedTaskIds());
        } catch (IOException e) {
            log.severe("Error closing output file: " + e.getMessage());
        }
    }

    static void printSummary(List<Result> results, List<Integer> failed) {
        Set<Integer> seen = new HashSet<>(failed);
        for (Result r : results) seen.add(r.taskId());
        int handled = results.size() + failed.size();

        System.out.println("\n=========== SUMMARY (Java) ===========");
        System.out.println("Tasks submitted : " + NUM_TASKS);
        System.out.println("Completed       : " + results.size());
        System.out.println("Failed          : " + failed.size() + " " + failed);
        System.out.println("Missing/duplicate tasks: "
                + (handled == NUM_TASKS && seen.size() == NUM_TASKS ? "none" : "FOUND"));
        System.out.println("Results written to " + OUTPUT_FILE);
    }
}

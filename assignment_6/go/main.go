// Multi-threaded Data Processing System (Go).
// Worker goroutines take tasks from a shared channel-backed queue, process them,
// and save results to a shared list and an output file.
// Run: go run .
package main

import (
	"bufio"
	"errors"
	"fmt"
	"log"
	"math/rand"
	"os"
	"sync"
	"time"
)

const (
	numWorkers = 4
	numTasks   = 20
	outputFile = "results_go.txt"
)

var (
	ErrQueueEmpty  = errors.New("queue is empty and closed")
	ErrQueueClosed = errors.New("queue is closed")
)

type Task struct {
	ID, Value int
}

type Result struct {
	TaskID int
	Worker string
	Input  int
	Output int64
}

// ---------- Shared task queue ----------

// TaskQueue is a concurrency-safe queue backed by a buffered channel.
// The mutex only guards the closed flag so AddTask never sends on a closed channel.
type TaskQueue struct {
	tasks  chan Task
	mu     sync.Mutex
	closed bool
}

func NewTaskQueue(capacity int) *TaskQueue {
	return &TaskQueue{tasks: make(chan Task, capacity)}
}

func (q *TaskQueue) AddTask(t Task) error {
	q.mu.Lock()
	defer q.mu.Unlock()
	if q.closed {
		return ErrQueueClosed
	}
	q.tasks <- t // never blocks: the buffer holds every task
	return nil
}

// GetTask blocks until a task is available. It returns ErrQueueEmpty once the
// queue is closed and drained, which tells the worker to stop.
func (q *TaskQueue) GetTask() (Task, error) {
	t, ok := <-q.tasks
	if !ok {
		return Task{}, ErrQueueEmpty
	}
	return t, nil
}

// Close signals that no more tasks will be added; waiting workers wake up and exit.
func (q *TaskQueue) Close() {
	q.mu.Lock()
	defer q.mu.Unlock()
	if !q.closed {
		q.closed = true
		close(q.tasks)
	}
}

// ---------- Shared results ----------

// ResultStore holds the results list and output file, both written under one mutex.
type ResultStore struct {
	mu      sync.Mutex
	results []Result
	failed  []int
	file    *os.File // nil if the file could not be opened
	writer  *bufio.Writer
}

func NewResultStore(path string) (*ResultStore, error) {
	f, err := os.Create(path)
	if err != nil {
		return &ResultStore{}, err // still usable, results stay in memory only
	}
	return &ResultStore{file: f, writer: bufio.NewWriter(f)}, nil
}

func (s *ResultStore) AddResult(r Result) error {
	s.mu.Lock()
	defer s.mu.Unlock()
	s.results = append(s.results, r)
	return s.write(fmt.Sprintf("task=%d worker=%s input=%d output=%d", r.TaskID, r.Worker, r.Input, r.Output))
}

func (s *ResultStore) AddFailure(taskID int, reason string) error {
	s.mu.Lock()
	defer s.mu.Unlock()
	s.failed = append(s.failed, taskID)
	return s.write(fmt.Sprintf("task=%d FAILED: %s", taskID, reason))
}

func (s *ResultStore) write(line string) error {
	if s.writer == nil {
		return nil
	}
	_, err := fmt.Fprintln(s.writer, line)
	return err
}

// Close flushes buffered output and closes the file, returning any errors.
func (s *ResultStore) Close() error {
	if s.file == nil {
		return nil
	}
	flushErr := s.writer.Flush()
	closeErr := s.file.Close()
	return errors.Join(flushErr, closeErr)
}

// ---------- Worker ----------

// process simulates computational work: waits 100-300 ms, then returns the sum of squares 1..value.
func process(t Task) (int64, error) {
	if t.Value < 0 {
		return 0, fmt.Errorf("negative input %d", t.Value)
	}
	time.Sleep(time.Duration(100+rand.Intn(200)) * time.Millisecond)
	var sum int64
	for i := 1; i <= t.Value; i++ {
		sum += int64(i) * int64(i)
	}
	return sum, nil
}

func worker(id int, q *TaskQueue, store *ResultStore, wg *sync.WaitGroup) {
	name := fmt.Sprintf("Worker-%d", id)
	defer wg.Done() // always runs, so main never waits forever
	defer func() {
		if r := recover(); r != nil {
			log.Printf("ERROR   %s recovered from panic: %v", name, r)
		}
	}()

	log.Printf("INFO    %s started", name)
	completed := 0
	for {
		task, err := q.GetTask()
		if errors.Is(err, ErrQueueEmpty) {
			break // normal shutdown: no tasks left
		}

		output, err := process(task)
		if err != nil {
			log.Printf("WARNING %s error on task %d: %v", name, task.ID, err)
			if err := store.AddFailure(task.ID, err.Error()); err != nil {
				log.Printf("ERROR   %s could not write failure for task %d: %v", name, task.ID, err)
			}
			continue
		}
		if err := store.AddResult(Result{task.ID, name, task.Value, output}); err != nil {
			log.Printf("ERROR   %s could not write result for task %d: %v", name, task.ID, err)
		}
		completed++
		log.Printf("INFO    %s completed task %d", name, task.ID)
	}
	log.Printf("INFO    %s finished (%d tasks completed)", name, completed)
}

// ---------- Main ----------

func main() {
	log.SetFlags(log.Ltime | log.Lmicroseconds)

	store, err := NewResultStore(outputFile)
	if err != nil {
		log.Printf("ERROR   could not open %s, keeping results in memory only: %v", outputFile, err)
	}
	defer func() {
		if err := store.Close(); err != nil {
			log.Printf("ERROR   closing output file: %v", err)
		}
	}()

	queue := NewTaskQueue(numTasks)
	var wg sync.WaitGroup
	for i := 1; i <= numWorkers; i++ {
		wg.Add(1)
		go worker(i, queue, store, &wg)
	}

	// Producer: every 7th task has invalid (negative) data to show error handling.
	for i := 1; i <= numTasks; i++ {
		value := i * 5
		if i%7 == 0 {
			value = -i
		}
		if err := queue.AddTask(Task{i, value}); err != nil {
			log.Printf("ERROR   could not add task %d: %v", i, err)
		}
	}
	queue.Close()
	log.Printf("INFO    Main added %d tasks and closed the queue", numTasks)

	wg.Wait() // safe termination: wait for every worker to exit
	printSummary(store)
}

func printSummary(s *ResultStore) {
	s.mu.Lock()
	defer s.mu.Unlock()
	seen := map[int]bool{}
	for _, r := range s.results {
		seen[r.TaskID] = true
	}
	for _, id := range s.failed {
		seen[id] = true
	}
	status := "none"
	if len(s.results)+len(s.failed) != numTasks || len(seen) != numTasks {
		status = "FOUND"
	}

	fmt.Println("\n=========== SUMMARY (Go) ===========")
	fmt.Printf("Tasks submitted : %d\n", numTasks)
	fmt.Printf("Completed       : %d\n", len(s.results))
	fmt.Printf("Failed          : %d %v\n", len(s.failed), s.failed)
	fmt.Printf("Missing/duplicate tasks: %s\n", status)
	fmt.Printf("Results written to %s\n", outputFile)
}

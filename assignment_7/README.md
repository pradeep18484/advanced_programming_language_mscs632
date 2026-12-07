# Mean, Median and Mode — C, OCaml & Python

Calculates the mean, median, and mode(s) of a list of integers in three paradigms:

| Language | Paradigm | Approach |
|---|---|---|
| C | Procedural | Arrays, `qsort`, counting runs in a sorted array, manual `malloc`/`free` |
| OCaml | Functional | Immutable lists, `List.fold_left` / `fold_right`, `List.filter`, `List.map` |
| Python | Object-oriented | `StatisticsCalculator` class with `mean()`, `median()`, `mode()`, using a list and a dictionary |

All three print the same results. With no arguments they use sample data; pass integers to use your own. Every value with the highest count is reported as a mode, and invalid input is rejected with an error.

## Run

Run these commands from the `assignment_7` folder.

**C**
```bash
cd c
clang -std=c11 -Wall stats.c -o stats
./stats
./stats 4 8 15 16 23 42
```
`gcc` works the same way.

**OCaml** (on macOS: `brew install ocaml`)
```bash
cd ocaml
ocaml stats.ml
ocaml stats.ml 4 8 15 16 23 42
```

**Python** (3.8+)
```bash
cd python
python3 stats.py
python3 stats.py 4 8 15 16 23 42
```

## Sample output

```
=== Statistics (C, procedural) ===
Data:   12, 7, 3, 7, 9, 3, 15, 7, 3, 10
Sorted: 3, 3, 3, 7, 7, 7, 9, 10, 12, 15
Count:  10
Mean:   7.60
Median: 7.00
Mode:   3, 7 (appears 3 times)
```

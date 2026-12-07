/*
 * Mean, median and mode of a list of integers (C, procedural).
 * Build: clang -std=c11 -Wall stats.c -o stats
 * Run:   ./stats              (uses sample data)
 *        ./stats 4 8 15 16 23 42
 */
#include <errno.h>
#include <limits.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>

static const int SAMPLE[] = {12, 7, 3, 7, 9, 3, 15, 7, 3, 10};

/* Parses command-line arguments into a newly allocated array. Returns NULL on bad input. */
int *parse_args(int argc, char *argv[], size_t *count) {
    size_t n = (size_t)(argc - 1);
    int *values = malloc(n * sizeof *values);
    if (values == NULL) return NULL;

    for (size_t i = 0; i < n; i++) {
        char *end;
        errno = 0;
        long v = strtol(argv[i + 1], &end, 10);
        if (*argv[i + 1] == '\0' || *end != '\0' || errno == ERANGE || v < INT_MIN || v > INT_MAX) {
            fprintf(stderr, "Error: '%s' is not a valid integer\n", argv[i + 1]);
            free(values);
            return NULL;
        }
        values[i] = (int)v;
    }
    *count = n;
    return values;
}

int compare_ints(const void *a, const void *b) {
    int x = *(const int *)a, y = *(const int *)b;
    return (x > y) - (x < y);
}

double mean(const int *values, size_t n) {
    long long sum = 0;
    for (size_t i = 0; i < n; i++) sum += values[i];
    return (double)sum / n;
}

/* Expects a sorted array. */
double median(const int *sorted, size_t n) {
    if (n % 2 == 1) return sorted[n / 2];
    return (sorted[n / 2 - 1] + (double)sorted[n / 2]) / 2.0;
}

/*
 * Expects a sorted array, so equal values sit next to each other.
 * Writes every value with the highest count into modes and returns how many there are.
 */
size_t mode(const int *sorted, size_t n, int *modes, int *max_count) {
    *max_count = 0;
    size_t found = 0;
    size_t i = 0;
    while (i < n) {
        size_t run = 1;
        while (i + run < n && sorted[i + run] == sorted[i]) run++;

        if ((int)run > *max_count) {
            *max_count = (int)run;
            found = 0;
        }
        if ((int)run == *max_count) modes[found++] = sorted[i];
        i += run;
    }
    return found;
}

void print_list(const char *label, const int *values, size_t n) {
    printf("%s", label);
    for (size_t i = 0; i < n; i++) printf("%s%d", i ? ", " : "", values[i]);
    printf("\n");
}

int main(int argc, char *argv[]) {
    size_t n;
    int *values;

    if (argc > 1) {
        values = parse_args(argc, argv, &n);
        if (values == NULL) return 1;
    } else {
        n = sizeof SAMPLE / sizeof SAMPLE[0];
        values = malloc(n * sizeof *values);
        if (values == NULL) {
            fprintf(stderr, "Error: out of memory\n");
            return 1;
        }
        memcpy(values, SAMPLE, n * sizeof *values);
    }

    /* Sort a copy so the original order can still be printed. */
    int *sorted = malloc(n * sizeof *sorted);
    int *modes = malloc(n * sizeof *modes);
    if (sorted == NULL || modes == NULL) {
        fprintf(stderr, "Error: out of memory\n");
        free(values);
        free(sorted);
        free(modes);
        return 1;
    }
    memcpy(sorted, values, n * sizeof *sorted);
    qsort(sorted, n, sizeof *sorted, compare_ints);

    int max_count;
    size_t mode_count = mode(sorted, n, modes, &max_count);

    printf("=== Statistics (C, procedural) ===\n");
    print_list("Data:   ", values, n);
    print_list("Sorted: ", sorted, n);
    printf("Count:  %zu\n", n);
    printf("Mean:   %.2f\n", mean(values, n));
    printf("Median: %.2f\n", median(sorted, n));
    if (max_count == 1 && n > 1) {
        printf("Mode:   none (every value appears once)\n");
    } else {
        printf("Mode:   ");
        for (size_t i = 0; i < mode_count; i++) printf("%s%d", i ? ", " : "", modes[i]);
        printf(" (appears %d time%s)\n", max_count, max_count == 1 ? "" : "s");
    }

    /* No garbage collector: release every allocation. */
    free(values);
    free(sorted);
    free(modes);
    return 0;
}

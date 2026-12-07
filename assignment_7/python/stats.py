"""Mean, median and mode of a list of integers (Python, object-oriented).

Run: python3 stats.py                     (uses sample data)
     python3 stats.py 4 8 15 16 23 42
"""
import sys

SAMPLE = [12, 7, 3, 7, 9, 3, 15, 7, 3, 10]


class StatisticsCalculator:
    """Holds a list of integers and calculates statistics on it.

    The data is stored in private attributes and is only read through methods,
    so it cannot be changed after the calculator is created.
    """

    def __init__(self, data):
        if not data:
            raise ValueError("data must contain at least one integer")
        self._data = list(data)  # private copy, so changes to the caller's list don't affect it
        self._sorted = sorted(self._data)

    @property
    def data(self):
        return list(self._data)

    @property
    def sorted_data(self):
        return list(self._sorted)

    def count(self):
        return len(self._data)

    def mean(self):
        return sum(self._data) / len(self._data)

    def median(self):
        n = len(self._sorted)
        mid = n // 2
        if n % 2 == 1:
            return float(self._sorted[mid])
        return (self._sorted[mid - 1] + self._sorted[mid]) / 2

    def mode(self):
        """Returns (modes, count): every value with the highest count, and that count."""
        counts = {}
        for value in self._data:
            counts[value] = counts.get(value, 0) + 1
        max_count = max(counts.values())
        modes = sorted(value for value, c in counts.items() if c == max_count)
        return modes, max_count

    def report(self):
        modes, max_count = self.mode()
        print("=== Statistics (Python, object-oriented) ===")
        print("Data:  ", ", ".join(map(str, self._data)))
        print("Sorted:", ", ".join(map(str, self._sorted)))
        print(f"Count:  {self.count()}")
        print(f"Mean:   {self.mean():.2f}")
        print(f"Median: {self.median():.2f}")
        if max_count == 1 and self.count() > 1:
            print("Mode:   none (every value appears once)")
        else:
            times = "time" if max_count == 1 else "times"
            print(f"Mode:   {', '.join(map(str, modes))} (appears {max_count} {times})")


def parse_args(args):
    values = []
    for arg in args:
        try:
            values.append(int(arg))
        except ValueError:
            print(f"Error: '{arg}' is not a valid integer", file=sys.stderr)
            sys.exit(1)
    return values


if __name__ == "__main__":
    data = parse_args(sys.argv[1:]) if len(sys.argv) > 1 else SAMPLE
    StatisticsCalculator(data).report()

# Family Tree — Prolog

A four-generation family tree in SWI-Prolog, with facts for `male/1`, `female/1`, and `parent/2`, and rules that infer every other relationship.

```
arthur + margaret
├── robert + susan ── daniel + rachel ── ava, noah
│                 └── emily
├── linda + paul ──── sophie + mark ──── mia
│                 └── oliver
└── james + nina ──── lucas
```

| Rule | Meaning |
|---|---|
| `ancestor_at(A, D, N)` | Recursive: A is N generations above D |
| `grandparent/2`, `great_grandparent/2` | Built on `ancestor_at` with N = 2 and N = 3 |
| `sibling/2`, `brother/2`, `sister/2` | Share at least one parent |
| `cousin/2` | Their parents are siblings |
| `aunt_or_uncle/2` | Sibling of a parent |
| `ancestor/2`, `descendant/2` | Recursive, any number of generations |
| `children_of/2`, `siblings_of/2`, `cousins_of/2`, `descendants_of/2`, ... | Collect all answers into a sorted list |

## Run

Requires [SWI-Prolog](https://www.swi-prolog.org/) (on macOS: `brew install swi-prolog`).

Run every sample query at once:
```bash
swipl -q -g run_queries -t halt family.pl
```

Or load the file and ask your own questions:
```bash
swipl family.pl
```
```prolog
?- children_of(arthur, L).
?- sibling(X, emily).
?- cousin(daniel, sophie).
?- descendants_of(robert, L).
```

See [sample_queries.md](sample_queries.md) for every sample query and its expected output.

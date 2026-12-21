# Smith-Waterman Algorithm

Analysis of protein structure and sequence is very important in bioinformatics, especially
for understanding how cells work, which makes it easier to make drugs for metabolic
pathways. Sequence alignment is a method for figuring out the relationships between
sequences by finding the regions where they are similar.

The Smith-Waterman algorithm performs *local* alignment: rather than comparing two
sequences end to end, it finds the pair of regions that are most similar, allowing
mismatches and gaps.

This project is a Java implementation with a command line and a small web page that shows
the alignment and the scoring matrix it was read from.

## Run it

You need a JDK 21 or newer. Gradle is downloaded by the wrapper.

```sh
./gradlew run                                         # web UI on http://localhost:8080
./gradlew run --args="serve --port 9000"
./gradlew run --args="align TGTTACGG GGTTGACTA"
./gradlew run --args="file src/main/resources/DNA_data.txt --match 2 --mismatch -1 --gap -1"
```

```
Score: 13
A[2..6]  GTT-AC
         ||| ||
B[2..7]  GTTGAC
Identity: 5/6, gaps: 1
```

`align` takes two sequences, `file` aligns each sequence of a FASTA file with the next one.
Scoring defaults to match `3`, mismatch `-3`, gap `-2`.

## How it works

For sequences `a` and `b`, a matrix `H` is filled with

```
H[i][j] = max(0,
              H[i-1][j-1] + (a[i] == b[j] ? match : mismatch),
              H[i-1][j]   + gap,
              H[i][j-1]   + gap)
```

The highest cell is where the best local alignment ends. Walking back from it until a
zero gives the alignment. Time and memory are both `O(len(a) × len(b))`.

## Develop

```sh
./gradlew build      # compile with warnings as errors, run the tests
```

- [`docs/SPEC.md`](docs/SPEC.md) lists the requirements; each test names the one it proves.
- [`CLAUDE.md`](CLAUDE.md) holds the conventions for working on the code with an AI agent.

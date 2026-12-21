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

### Proteins

```sh
./gradlew run --args="align HEAGAWGHEE PAWHEAE --matrix blosum62 --gap-open -4 --gap-extend -1"
```

`--matrix blosum62` scores pairs of amino acids with the BLOSUM62 table, so residues that
often replace each other count as similar rather than simply different. Gaps are affine:
opening one (`--gap-open`, default `-11`) costs more than extending it (`--gap-extend`,
default `-1`).

### 3D structures

In the web page, switch to **Protein**, type a Protein Data Bank identifier (for example
`1A3N`, haemoglobin) and load a chain into either sequence. After alignment the chain is
drawn in 3D with the aligned region coloured: identical, similar, different, or facing a
gap. Pointing at a column of the alignment highlights the residue in the structure, and the
other way round. This needs an internet connection: the structure comes from the RCSB
Protein Data Bank and the viewer (3Dmol.js) from a CDN.

## How it works

For sequences `a` and `b`, a matrix `H` is filled with

```
H[i][j] = max(0,
              H[i-1][j-1] + s(a[i], b[j]),     substitution score of the two letters
              F[i][j],                         best score ending with a gap in b
              E[i][j])                         best score ending with a gap in a

E[i][j] = max(H[i][j-1] + gapOpen, E[i][j-1] + gapExtend)
F[i][j] = max(H[i-1][j] + gapOpen, F[i-1][j] + gapExtend)
```

The highest cell is where the best local alignment ends. Walking back from it until a
zero gives the alignment. Time and memory are both `O(len(a) × len(b))`.

## Develop

```sh
./gradlew build      # compile with warnings as errors, run the tests
```

- [`docs/SPEC.md`](docs/SPEC.md) lists the requirements; each test names the one it proves.
- [`CLAUDE.md`](CLAUDE.md) holds the conventions for working on the code with an AI agent.

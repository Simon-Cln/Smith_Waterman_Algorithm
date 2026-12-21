# Specification

What the program must do. Each requirement has an ID; the test that proves it carries the
same ID in its comment. Change the spec and the test first, then the code.

## Algorithm

| ID | Requirement |
|---|---|
| ALG-1 | The score matrix `H` follows the Smith-Waterman recurrence: `H[i][j] = max(0, H[i-1][j-1] + s(a_i, b_j), E[i][j], F[i][j])`, with the first row and column at 0. `s` is the substitution score of the two letters; `E` and `F` are the best scores of an alignment ending with a gap in A or in B (ALG-6). |
| ALG-2 | `H` has `len(a)+1` rows and `len(b)+1` columns. The two sequences may have different lengths. |
| ALG-3 | The alignment ends at the highest cell of `H`. On a tie, the first one in row-major order wins. The traceback stops at the first cell equal to 0 and, when several moves explain a cell, prefers diagonal, then up (gap in B), then left (gap in A); inside a gap it closes the gap as soon as that explains the score. The result is therefore deterministic. |
| ALG-4 | When no cell is above 0 (nothing in common, or an empty sequence) the score is 0 and the alignment is empty. This is not an error. |
| ALG-5 | The reported score equals the score recomputed from the two aligned strings, the aligned strings without `-` are exactly `a[startA, endA)` and `b[startB, endB)`, the path has one cell per alignment column, and an alignment never starts or ends with a gap. |
| ALG-6 | Gap penalties are affine (Gotoh): a gap of length `k` scores `gapOpen + (k - 1) × gapExtend`. `E[i][j] = max(H[i][j-1] + gapOpen, E[i][j-1] + gapExtend)` and `F[i][j] = max(H[i-1][j] + gapOpen, F[i-1][j] + gapExtend)`. With `gapOpen = gapExtend` the penalty is linear. |

## Substitution scores

| ID | Requirement |
|---|---|
| SUB-1 | `simple` scores `match` for equal letters and `mismatch` otherwise. `blosum62` uses the BLOSUM62 table as distributed by NCBI, for the 20 amino acids plus B, Z and X; any other letter scores as X. |
| SUB-2 | Each alignment column is classed as identical, similar (different letters with a positive substitution score), other, or gap. Identical and similar columns together are the positives. |

## Input

| ID | Requirement |
|---|---|
| IN-1 | A sequence is normalised before use: whitespace removed, letters upper-cased. Anything other than `A`-`Z` is rejected with a message naming the character. |
| IN-2 | Scoring: `match > 0`, `mismatch <= 0`, `gapOpen < 0`, `gapExtend < 0`, `gapExtend >= gapOpen` (extending never costs more than opening), all within ±1000. `gap` sets both gap values. Defaults: `simple` with `3 / -3` and gap `-2`; `blosum62` with gap opening `-11` and extension `-1`. `match` and `mismatch` are rejected with `blosum62`. |

## FASTA files

| ID | Requirement |
|---|---|
| FA-1 | A line starting with `>` opens a new sequence and gives its name. |
| FA-2 | A sequence may have any length and span several lines. Blank lines and lines starting with `;` are ignored. `\n` and `\r\n` are both accepted. |
| FA-3 | Sequence text before any header is named `sequence N`. |
| FA-4 | A header with no sequence, or an invalid character, is an error that names the culprit. |

## Protein structures

| ID | Requirement |
|---|---|
| PDB-1 | A PDB-format file is read from its `ATOM` records, first model only. Each protein chain gives a sequence (one letter per residue that has coordinates) and the residue number of each letter. Unknown residue names give `X`. |
| PDB-2 | Alternate locations of one residue count once. Nucleic-acid chains, water and ligands are left out. The title is the `TITLE` lines joined. |
| PDB-3 | A file with no protein chain is an error. |
| PDB-4 | A PDB identifier is one digit followed by three letters or digits; it is upper-cased, and anything else is rejected before any network request. |

## Command line

| ID | Requirement |
|---|---|
| CLI-1 | `align <a> <b>` prints the score, the three-line alignment with 1-based positions, identity and gap counts. |
| CLI-2 | `file <fasta>` aligns each sequence with the next one (N sequences give N-1 comparisons). |
| CLI-3 | A usage mistake prints an error and the usage on stderr and exits with 2; an unreadable file exits with 1. |
| CLI-4 | `--matrix blosum62` aligns proteins; `--gap-open` and `--gap-extend` set the affine penalty; the output then also counts similar positions. |

## Web UI

| ID | Requirement |
|---|---|
| UI-1 | `serve` starts an HTTP server on the loopback interface only (default port 8080) and serves the page at `/`. The page's own files are served by flat name (`/app.js`); any other path, including one with a folder, returns 404. |
| UI-2 | `POST /api/align` (form fields `a`, `b`, optional `match`, `mismatch`, `gap`) returns the alignment as JSON: sequences, scoring used, score, aligned strings, midline, positions, match, positive and gap counts, traceback path, matrix. |
| UI-3 | Invalid input returns status 400 and `{"error": "..."}`; the page shows that message. Sequences are limited to 1000 letters. |
| UI-4 | The matrix is `null` in the response when either sequence is longer than 100 letters; the page then leaves the grid out. |
| UI-5 | `GET /api/samples` returns the bundled sample sequences, which the page offers in a menu. |
| UI-6 | `POST /api/align` accepts `scoring=simple` or `scoring=blosum62`, `gapOpen` and `gapExtend`. With the matrix, the response carries three more grids of the same size: `pair` (substitution score of each cell), `gapA` (`E`) and `gapB` (`F`), so the page can explain every cell. |
| UI-7 | `GET /api/structure?id=XXXX` returns a Protein Data Bank entry: identifier, title, protein chains (identifier, sequence, residue numbers) and the PDB text. Only the identifier is sent to the Protein Data Bank; recent entries are kept in memory. |
| UI-8 | An invalid or unknown identifier returns 400 with a message; a Protein Data Bank that cannot be reached returns 502. |
| UI-9 | In protein mode the page loads a chain by PDB identifier into either sequence. After alignment, each loaded chain is drawn in 3D with its residues coloured as identical, similar, different, facing a gap, or outside the alignment. Pointing at an alignment column highlights the residue in each structure, and pointing at a residue highlights its column. The 3D viewer (3Dmol.js, pinned version with an integrity hash) is fetched from a CDN only when a structure is shown. |

## Out of scope for now

Other substitution matrices (PAM, other BLOSUM), reporting several alignments,
linear-memory alignment for long sequences, structures from AlphaFold or in mmCIF format,
superposing two structures and measuring their distance (RMSD).

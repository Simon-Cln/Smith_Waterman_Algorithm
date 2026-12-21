# Specification

What the program must do. Each requirement has an ID; the test that proves it carries the
same ID in its comment. Change the spec and the test first, then the code.

## Algorithm

| ID | Requirement |
|---|---|
| ALG-1 | The score matrix `H` follows the Smith-Waterman recurrence with a linear gap penalty: `H[i][j] = max(0, H[i-1][j-1] + s(a_i, b_j), H[i-1][j] + gap, H[i][j-1] + gap)`, with the first row and column at 0. `s` is `match` for equal letters, `mismatch` otherwise. |
| ALG-2 | `H` has `len(a)+1` rows and `len(b)+1` columns. The two sequences may have different lengths. |
| ALG-3 | The alignment ends at the highest cell of `H`. On a tie, the first one in row-major order wins. The traceback stops at the first cell equal to 0 and, when several moves explain a cell, prefers diagonal, then up (gap in B), then left (gap in A). The result is therefore deterministic. |
| ALG-4 | When no cell is above 0 (nothing in common, or an empty sequence) the score is 0 and the alignment is empty. This is not an error. |
| ALG-5 | The reported score equals the score recomputed from the two aligned strings, the aligned strings without `-` are exactly `a[startA, endA)` and `b[startB, endB)`, and an alignment never starts or ends with a gap. |

## Input

| ID | Requirement |
|---|---|
| IN-1 | A sequence is normalised before use: whitespace removed, letters upper-cased. Anything other than `A`-`Z` is rejected with a message naming the character. |
| IN-2 | Scoring: `match > 0`, `mismatch <= 0`, `gap < 0`, all within ±1000. Defaults: `3 / -3 / -2`. |

## FASTA files

| ID | Requirement |
|---|---|
| FA-1 | A line starting with `>` opens a new sequence and gives its name. |
| FA-2 | A sequence may have any length and span several lines. Blank lines and lines starting with `;` are ignored. `\n` and `\r\n` are both accepted. |
| FA-3 | Sequence text before any header is named `sequence N`. |
| FA-4 | A header with no sequence, or an invalid character, is an error that names the culprit. |

## Command line

| ID | Requirement |
|---|---|
| CLI-1 | `align <a> <b>` prints the score, the three-line alignment with 1-based positions, identity and gap counts. |
| CLI-2 | `file <fasta>` aligns each sequence with the next one (N sequences give N-1 comparisons). |
| CLI-3 | A usage mistake prints an error and the usage on stderr and exits with 2; an unreadable file exits with 1. |

## Web UI

| ID | Requirement |
|---|---|
| UI-1 | `serve` starts an HTTP server on the loopback interface only (default port 8080) and serves the page at `/`. |
| UI-2 | `POST /api/align` (form fields `a`, `b`, optional `match`, `mismatch`, `gap`) returns the alignment as JSON: sequences, score, aligned strings, positions, match and gap counts, traceback path, matrix. |
| UI-3 | Invalid input returns status 400 and `{"error": "..."}`; the page shows that message. Sequences are limited to 1000 letters. |
| UI-4 | The matrix is `null` in the response when either sequence is longer than 100 letters; the page says so instead of drawing it. |
| UI-5 | `GET /api/samples` returns the bundled sample sequences, which the page offers in a menu. |

## Out of scope for now

Affine gap penalties (Gotoh), substitution matrices (BLOSUM, PAM), reporting several
alignments, linear-memory alignment for long sequences.

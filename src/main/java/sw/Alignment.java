package sw;

import java.util.List;

/**
 * Result of a local alignment.
 *
 * @param a        first sequence, normalised
 * @param b        second sequence, normalised
 * @param scheme   scoring used
 * @param score    best local score (0 when nothing aligns)
 * @param alignedA aligned part of {@code a}, with '-' for gaps
 * @param alignedB aligned part of {@code b}, with '-' for gaps
 * @param startA   0-based index in {@code a} where the alignment starts (inclusive)
 * @param endA     0-based index in {@code a} where the alignment ends (exclusive)
 * @param startB   same as {@code startA}, for {@code b}
 * @param endB     same as {@code endA}, for {@code b}
 * @param matrix   scoring matrix H, (a.length()+1) x (b.length()+1)
 * @param gapInA   matrix E: best score of an alignment ending with a gap in {@code a}; borders unused
 * @param gapInB   matrix F: best score of an alignment ending with a gap in {@code b}; borders unused
 * @param path     traceback cells {row, column}, one per alignment column, from start to end
 */
public record Alignment(
        String a,
        String b,
        ScoringScheme scheme,
        int score,
        String alignedA,
        String alignedB,
        int startA,
        int endA,
        int startB,
        int endB,
        int[][] matrix,
        int[][] gapInA,
        int[][] gapInB,
        List<int[]> path) {

    public int length() {
        return alignedA.length();
    }

    /** Columns where both letters are the same. */
    public int matches() {
        return count('|');
    }

    /** Columns that score above zero: identical letters, and similar ones under a substitution matrix. */
    public int positives() {
        return count('|') + count('+');
    }

    /** Columns that hold a gap. */
    public int gaps() {
        return count(' ');
    }

    /** One symbol per column: '|' identical, '+' different but scoring above zero, '.' other, ' ' gap. */
    public String midline() {
        StringBuilder mid = new StringBuilder(alignedA.length());
        for (int i = 0; i < alignedA.length(); i++) {
            char x = alignedA.charAt(i);
            char y = alignedB.charAt(i);
            if (x == '-' || y == '-') {
                mid.append(' ');
            } else if (x == y) {
                mid.append('|');
            } else {
                mid.append(scheme.score(x, y) > 0 ? '+' : '.');
            }
        }
        return mid.toString();
    }

    private int count(char symbol) {
        String mid = midline();
        int count = 0;
        for (int i = 0; i < mid.length(); i++) {
            if (mid.charAt(i) == symbol) {
                count++;
            }
        }
        return count;
    }
}

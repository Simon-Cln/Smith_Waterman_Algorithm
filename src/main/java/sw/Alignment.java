package sw;

import java.util.List;

/**
 * Result of a local alignment.
 *
 * @param a        first sequence, normalised
 * @param b        second sequence, normalised
 * @param score    best local score (0 when nothing aligns)
 * @param alignedA aligned part of {@code a}, with '-' for gaps
 * @param alignedB aligned part of {@code b}, with '-' for gaps
 * @param startA   0-based index in {@code a} where the alignment starts (inclusive)
 * @param endA     0-based index in {@code a} where the alignment ends (exclusive)
 * @param startB   same as {@code startA}, for {@code b}
 * @param endB     same as {@code endA}, for {@code b}
 * @param matrix   scoring matrix, (a.length()+1) x (b.length()+1)
 * @param path     traceback cells {row, column} from the start to the end of the alignment
 */
public record Alignment(
        String a,
        String b,
        int score,
        String alignedA,
        String alignedB,
        int startA,
        int endA,
        int startB,
        int endB,
        int[][] matrix,
        List<int[]> path) {

    public int length() {
        return alignedA.length();
    }

    public int matches() {
        int count = 0;
        for (int i = 0; i < alignedA.length(); i++) {
            if (alignedA.charAt(i) == alignedB.charAt(i)) {
                count++;
            }
        }
        return count;
    }

    public int gaps() {
        int count = 0;
        for (int i = 0; i < alignedA.length(); i++) {
            if (alignedA.charAt(i) == '-' || alignedB.charAt(i) == '-') {
                count++;
            }
        }
        return count;
    }

    /** Middle line of the classic three-line display: '|' match, '.' mismatch, ' ' gap. */
    public String midline() {
        StringBuilder mid = new StringBuilder(alignedA.length());
        for (int i = 0; i < alignedA.length(); i++) {
            char x = alignedA.charAt(i);
            char y = alignedB.charAt(i);
            mid.append(x == '-' || y == '-' ? ' ' : x == y ? '|' : '.');
        }
        return mid.toString();
    }
}

package sw;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;

/**
 * Smith-Waterman local alignment with a linear gap penalty.
 *
 * <pre>
 * H[i][0] = H[0][j] = 0
 * H[i][j] = max(0,
 *               H[i-1][j-1] + s(a[i], b[j]),   // match / mismatch
 *               H[i-1][j]   + gap,             // gap in b
 *               H[i][j-1]   + gap)             // gap in a
 * </pre>
 *
 * The alignment ends at the highest cell (first one met in row-major order when tied)
 * and is traced back until a zero, preferring diagonal, then up, then left.
 */
public final class SmithWaterman {

    private SmithWaterman() {
    }

    public static Alignment align(String rawA, String rawB) {
        return align(rawA, rawB, ScoringScheme.DEFAULT);
    }

    public static Alignment align(String rawA, String rawB, ScoringScheme scheme) {
        String a = Sequences.normalize(rawA);
        String b = Sequences.normalize(rawB);
        int rows = a.length();
        int cols = b.length();

        int[][] h = new int[rows + 1][cols + 1];
        int best = 0;
        int bestI = 0;
        int bestJ = 0;
        for (int i = 1; i <= rows; i++) {
            for (int j = 1; j <= cols; j++) {
                int diagonal = h[i - 1][j - 1] + scheme.score(a.charAt(i - 1), b.charAt(j - 1));
                int up = h[i - 1][j] + scheme.gap();
                int left = h[i][j - 1] + scheme.gap();
                int value = Math.max(0, Math.max(diagonal, Math.max(up, left)));
                h[i][j] = value;
                if (value > best) {
                    best = value;
                    bestI = i;
                    bestJ = j;
                }
            }
        }

        StringBuilder alignedA = new StringBuilder();
        StringBuilder alignedB = new StringBuilder();
        Deque<int[]> path = new ArrayDeque<>();
        int i = bestI;
        int j = bestJ;
        while (h[i][j] > 0) {
            path.addFirst(new int[] {i, j});
            int value = h[i][j];
            if (value == h[i - 1][j - 1] + scheme.score(a.charAt(i - 1), b.charAt(j - 1))) {
                alignedA.append(a.charAt(i - 1));
                alignedB.append(b.charAt(j - 1));
                i--;
                j--;
            } else if (value == h[i - 1][j] + scheme.gap()) {
                alignedA.append(a.charAt(i - 1));
                alignedB.append('-');
                i--;
            } else {
                alignedA.append('-');
                alignedB.append(b.charAt(j - 1));
                j--;
            }
        }

        return new Alignment(
                a,
                b,
                best,
                alignedA.reverse().toString(),
                alignedB.reverse().toString(),
                i,
                bestI,
                j,
                bestJ,
                h,
                List.copyOf(path));
    }
}

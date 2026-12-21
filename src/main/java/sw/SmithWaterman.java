package sw;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;

/**
 * Smith-Waterman local alignment with an affine gap penalty (Gotoh's formulation).
 *
 * <pre>
 * E[i][j] = max(H[i][j-1] + open, E[i][j-1] + extend)      // ends with a gap in a
 * F[i][j] = max(H[i-1][j] + open, F[i-1][j] + extend)      // ends with a gap in b
 * H[i][j] = max(0, H[i-1][j-1] + s(a[i], b[j]), E[i][j], F[i][j])
 * H[i][0] = H[0][j] = 0
 * </pre>
 *
 * The alignment ends at the highest cell of H (first one met in row-major order when tied)
 * and is traced back until a zero, preferring diagonal, then up (gap in b), then left (gap in a).
 */
public final class SmithWaterman {

    /** Stands for minus infinity while leaving room to add penalties without overflow. */
    private static final int NEVER = Integer.MIN_VALUE / 2;

    private static final int IN_H = 0;
    private static final int IN_F = 1;
    private static final int IN_E = 2;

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
        int open = scheme.gapOpen();
        int extend = scheme.gapExtend();

        int[][] h = new int[rows + 1][cols + 1];
        int[][] e = new int[rows + 1][cols + 1];
        int[][] f = new int[rows + 1][cols + 1];
        for (int i = 0; i <= rows; i++) {
            e[i][0] = NEVER;
            f[i][0] = NEVER;
        }
        for (int j = 0; j <= cols; j++) {
            e[0][j] = NEVER;
            f[0][j] = NEVER;
        }

        int best = 0;
        int bestI = 0;
        int bestJ = 0;
        for (int i = 1; i <= rows; i++) {
            for (int j = 1; j <= cols; j++) {
                e[i][j] = Math.max(h[i][j - 1] + open, e[i][j - 1] + extend);
                f[i][j] = Math.max(h[i - 1][j] + open, f[i - 1][j] + extend);
                int diagonal = h[i - 1][j - 1] + scheme.score(a.charAt(i - 1), b.charAt(j - 1));
                int value = Math.max(0, Math.max(diagonal, Math.max(e[i][j], f[i][j])));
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
        int state = IN_H;
        while (state != IN_H || h[i][j] > 0) {
            if (state == IN_H) {
                if (h[i][j] == h[i - 1][j - 1] + scheme.score(a.charAt(i - 1), b.charAt(j - 1))) {
                    path.addFirst(new int[] {i, j});
                    alignedA.append(a.charAt(i - 1));
                    alignedB.append(b.charAt(j - 1));
                    i--;
                    j--;
                } else {
                    state = h[i][j] == f[i][j] ? IN_F : IN_E;
                }
            } else if (state == IN_F) {
                path.addFirst(new int[] {i, j});
                alignedA.append(a.charAt(i - 1));
                alignedB.append('-');
                state = f[i][j] == h[i - 1][j] + open ? IN_H : IN_F;
                i--;
            } else {
                path.addFirst(new int[] {i, j});
                alignedA.append('-');
                alignedB.append(b.charAt(j - 1));
                state = e[i][j] == h[i][j - 1] + open ? IN_H : IN_E;
                j--;
            }
        }

        return new Alignment(
                a,
                b,
                scheme,
                best,
                alignedA.reverse().toString(),
                alignedB.reverse().toString(),
                i,
                bestI,
                j,
                bestJ,
                h,
                e,
                f,
                List.copyOf(path));
    }
}

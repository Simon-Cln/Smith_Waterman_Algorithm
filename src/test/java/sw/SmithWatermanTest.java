package sw;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Random;
import org.junit.jupiter.api.Test;

class SmithWatermanTest {

    private static final ScoringScheme CLASSIC = new ScoringScheme(3, -3, -2);

    /** ALG-1, ALG-3: the worked example from the Smith-Waterman Wikipedia article. */
    @Test
    void referenceExampleWithGap() {
        Alignment r = SmithWaterman.align("TGTTACGG", "GGTTGACTA", CLASSIC);

        assertEquals(13, r.score());
        assertEquals("GTT-AC", r.alignedA());
        assertEquals("GTTGAC", r.alignedB());
        assertEquals(1, r.startA());
        assertEquals(6, r.endA());
        assertEquals(1, r.startB());
        assertEquals(7, r.endB());
        assertEquals("||| ||", r.midline());
        assertEquals(5, r.matches());
        assertEquals(1, r.gaps());
    }

    /** ALG-1: a mismatch inside a good region does not reset the score (the bug of the first version). */
    @Test
    void alignmentSurvivesAMismatch() {
        Alignment r = SmithWaterman.align("AAAACAAAA", "AAAAGAAAA", new ScoringScheme(2, -1, -2));

        assertEquals(15, r.score());
        assertEquals("AAAACAAAA", r.alignedA());
        assertEquals("AAAAGAAAA", r.alignedB());
    }

    @Test
    void identicalSequencesAlignCompletely() {
        Alignment r = SmithWaterman.align("GATTACA", "GATTACA", CLASSIC);

        assertEquals(21, r.score());
        assertEquals("GATTACA", r.alignedA());
        assertEquals("GATTACA", r.alignedB());
        assertEquals(0, r.startA());
        assertEquals(7, r.endA());
    }

    /** ALG-4 */
    @Test
    void nothingInCommonGivesAnEmptyAlignment() {
        Alignment r = SmithWaterman.align("AAAA", "TTTT", CLASSIC);

        assertEquals(0, r.score());
        assertEquals("", r.alignedA());
        assertEquals("", r.alignedB());
        assertTrue(r.path().isEmpty());
    }

    /** ALG-4 */
    @Test
    void emptySequenceIsAccepted() {
        assertEquals(0, SmithWaterman.align("", "ACGT", CLASSIC).score());
        assertEquals(0, SmithWaterman.align("ACGT", "", CLASSIC).score());
    }

    /** ALG-2: sequences of different lengths, which crashed the first version's display. */
    @Test
    void matrixHasOneExtraRowAndColumn() {
        Alignment r = SmithWaterman.align("ACG", "ACGTACGT", CLASSIC);

        assertEquals(4, r.matrix().length);
        assertEquals(9, r.matrix()[0].length);
        assertEquals(9, r.score());
    }

    /** IN-1 */
    @Test
    void inputIsNormalised() {
        Alignment r = SmithWaterman.align(" gat tac a\n", "GATTACA", CLASSIC);

        assertEquals("GATTACA", r.a());
        assertEquals(21, r.score());
    }

    /** IN-1 */
    @Test
    void invalidCharactersAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> SmithWaterman.align("ACGT1", "ACGT", CLASSIC));
        assertThrows(IllegalArgumentException.class, () -> SmithWaterman.align("ACGT", "AC-GT", CLASSIC));
        assertThrows(IllegalArgumentException.class, () -> SmithWaterman.align(null, "ACGT", CLASSIC));
    }

    /** IN-2 */
    @Test
    void scoringSchemeIsValidated() {
        assertThrows(IllegalArgumentException.class, () -> new ScoringScheme(0, -1, -1));
        assertThrows(IllegalArgumentException.class, () -> new ScoringScheme(1, 1, -1));
        assertThrows(IllegalArgumentException.class, () -> new ScoringScheme(1, -1, 0));
        assertThrows(IllegalArgumentException.class, () -> new ScoringScheme(1001, -1, -1));
    }

    /** ALG-1..ALG-5 on random inputs: the result must be consistent with itself and with a brute-force scan. */
    @Test
    void randomInputsSatisfyTheInvariants() {
        Random random = new Random(42);
        ScoringScheme[] schemes = {CLASSIC, new ScoringScheme(1, -1, -1), new ScoringScheme(5, 0, -3)};
        for (int round = 0; round < 300; round++) {
            String a = randomDna(random, random.nextInt(13));
            String b = randomDna(random, random.nextInt(13));
            ScoringScheme scheme = schemes[round % schemes.length];
            Alignment r = SmithWaterman.align(a, b, scheme);
            String context = a + " / " + b + " / " + scheme;

            assertEquals(r.score(), rescore(r, scheme), "score of the reported alignment: " + context);
            assertEquals(a.substring(r.startA(), r.endA()), r.alignedA().replace("-", ""), context);
            assertEquals(b.substring(r.startB(), r.endB()), r.alignedB().replace("-", ""), context);
            assertEquals(r.score(), SmithWaterman.align(b, a, scheme).score(), "symmetry: " + context);
            assertEquals(bruteForceBest(a, b, scheme), r.score(), "optimality: " + context);
            if (r.score() > 0) {
                assertTrue(r.alignedA().charAt(0) != '-' && r.alignedB().charAt(0) != '-', context);
                int last = r.length() - 1;
                assertTrue(r.alignedA().charAt(last) != '-' && r.alignedB().charAt(last) != '-', context);
            }
        }
    }

    private static String randomDna(Random random, int length) {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < length; i++) {
            out.append("ACGT".charAt(random.nextInt(4)));
        }
        return out.toString();
    }

    private static int rescore(Alignment r, ScoringScheme scheme) {
        int total = 0;
        for (int i = 0; i < r.length(); i++) {
            char x = r.alignedA().charAt(i);
            char y = r.alignedB().charAt(i);
            total += x == '-' || y == '-' ? scheme.gap() : scheme.score(x, y);
        }
        return total;
    }

    /** Independent oracle: best global alignment score over every pair of substrings. */
    private static int bruteForceBest(String a, String b, ScoringScheme scheme) {
        int best = 0;
        for (int i = 0; i <= a.length(); i++) {
            for (int j = 0; j <= b.length(); j++) {
                for (int k = i; k <= a.length(); k++) {
                    for (int l = j; l <= b.length(); l++) {
                        best = Math.max(best, global(a.substring(i, k), b.substring(j, l), scheme));
                    }
                }
            }
        }
        return best;
    }

    /** Needleman-Wunsch score of two whole strings. */
    private static int global(String x, String y, ScoringScheme scheme) {
        int[][] d = new int[x.length() + 1][y.length() + 1];
        for (int i = 1; i <= x.length(); i++) {
            d[i][0] = i * scheme.gap();
        }
        for (int j = 1; j <= y.length(); j++) {
            d[0][j] = j * scheme.gap();
        }
        for (int i = 1; i <= x.length(); i++) {
            for (int j = 1; j <= y.length(); j++) {
                d[i][j] = Math.max(
                        d[i - 1][j - 1] + scheme.score(x.charAt(i - 1), y.charAt(j - 1)),
                        Math.max(d[i - 1][j], d[i][j - 1]) + scheme.gap());
            }
        }
        return d[x.length()][y.length()];
    }
}

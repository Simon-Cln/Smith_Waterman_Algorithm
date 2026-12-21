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
        assertThrows(IllegalArgumentException.class, () -> new ScoringScheme(Blosum62.INSTANCE, -1, -2));
        assertThrows(IllegalArgumentException.class, () -> new ScoringScheme(Blosum62.INSTANCE, -5, 0));
    }

    /** ALG-6: one long gap is cheaper than several positions paid at the opening price. */
    @Test
    void affineGapsKeepALongGapTogether() {
        ScoringScheme affine = new ScoringScheme(new MatchMismatch(5, -4), -5, -1);
        Alignment r = SmithWaterman.align("AAACCCCTTT", "AAATTT", affine);

        assertEquals(22, r.score());
        assertEquals("AAACCCCTTT", r.alignedA());
        assertEquals("AAA----TTT", r.alignedB());
        assertEquals(4, r.gaps());

        Alignment linear = SmithWaterman.align("AAACCCCTTT", "AAATTT", new ScoringScheme(5, -4, -5));
        assertEquals(15, linear.score());
        assertEquals("AAA", linear.alignedA());
    }

    /** SUB-1 */
    @Test
    void blosum62HasTheReferenceValues() {
        Blosum62 m = Blosum62.INSTANCE;
        assertEquals(4, m.score('A', 'A'));
        assertEquals(11, m.score('W', 'W'));
        assertEquals(9, m.score('C', 'C'));
        assertEquals(2, m.score('I', 'L'));
        assertEquals(2, m.score('D', 'E'));
        assertEquals(3, m.score('F', 'Y'));
        assertEquals(-4, m.score('W', 'D'));
        assertEquals(-3, m.score('G', 'V'));
        assertEquals(-1, m.score('U', 'U'), "letters outside the table score as X");
        String letters = "ARNDCQEGHILKMFPSTWYVBZX";
        int total = 0;
        for (char x : letters.toCharArray()) {
            for (char y : letters.toCharArray()) {
                assertEquals(m.score(x, y), m.score(y, x), x + "/" + y);
                total += m.score(x, y);
            }
        }
        assertEquals(-543, total, "sum of the 23 x 23 table distributed by NCBI");
    }

    /** SUB-2: similar residues align under BLOSUM62 and are marked '+'. */
    @Test
    void proteinsAlignThroughSimilarResidues() {
        Alignment r = SmithWaterman.align("HEAGAWGHEE", "PAWHEAE", ScoringScheme.PROTEIN);

        assertEquals("HEA", r.alignedA());
        assertEquals(17, r.score(), "H/H 8 + E/E 5 + A/A 4");

        Alignment gapped = SmithWaterman.align("HEAGAWGHEE", "PAWHEAE", new ScoringScheme(Blosum62.INSTANCE, -4, -1));
        assertEquals("AWGHE-E", gapped.alignedA());
        assertEquals("AW-HEAE", gapped.alignedB());
        assertEquals(25, gapped.score(), "4 + 11 - 4 + 8 + 5 - 4 + 5");

        Alignment similar = SmithWaterman.align("WWILKDWW", "CCLIRECC", ScoringScheme.PROTEIN);
        assertEquals("ILKD", similar.alignedA());
        assertEquals("LIRE", similar.alignedB());
        assertEquals("++++", similar.midline());
        assertEquals(0, similar.matches());
        assertEquals(4, similar.positives());
        assertEquals(8, similar.score(), "I/L, L/I, K/R and D/E each score 2");
    }

    /** IN-2 */
    @Test
    void schemesAreBuiltFromOptionalSettings() {
        assertEquals(ScoringScheme.DEFAULT, ScoringScheme.of(null, null, null, null, null, null));
        assertEquals(ScoringScheme.PROTEIN, ScoringScheme.of("BLOSUM62", null, null, null, null, null));
        assertEquals(new ScoringScheme(2, -1, -4), ScoringScheme.of("simple", 2, -1, -4, null, null));
        assertEquals(new ScoringScheme(Blosum62.INSTANCE, -8, -2), ScoringScheme.of("blosum62", null, null, null, -8, -2));
        assertEquals(new ScoringScheme(Blosum62.INSTANCE, -1, -1), ScoringScheme.of("blosum62", null, null, null, -1, null));
        assertThrows(IllegalArgumentException.class, () -> ScoringScheme.of("pam250", null, null, null, null, null));
        assertThrows(IllegalArgumentException.class, () -> ScoringScheme.of("blosum62", 3, null, null, null, null));
    }

    /** ALG-1..ALG-6 on random inputs: the result must be consistent with itself and with a brute-force scan. */
    @Test
    void randomInputsSatisfyTheInvariants() {
        Random random = new Random(42);
        ScoringScheme[] schemes = {
            CLASSIC,
            new ScoringScheme(1, -1, -1),
            new ScoringScheme(5, 0, -3),
            new ScoringScheme(new MatchMismatch(4, -3), -6, -1),
            new ScoringScheme(new MatchMismatch(2, -2), -3, -2),
            ScoringScheme.PROTEIN,
            new ScoringScheme(Blosum62.INSTANCE, -4, -1),
        };
        for (int round = 0; round < 420; round++) {
            ScoringScheme scheme = schemes[round % schemes.length];
            String alphabet = scheme.substitution() instanceof Blosum62 ? "ACDEFGHIKLW" : "ACGT";
            String a = randomSequence(random, alphabet, random.nextInt(13));
            String b = randomSequence(random, alphabet, random.nextInt(13));
            Alignment r = SmithWaterman.align(a, b, scheme);
            String context = a + " / " + b + " / " + scheme;

            assertEquals(r.score(), rescore(r, scheme), "score of the reported alignment: " + context);
            assertEquals(a.substring(r.startA(), r.endA()), r.alignedA().replace("-", ""), context);
            assertEquals(b.substring(r.startB(), r.endB()), r.alignedB().replace("-", ""), context);
            assertEquals(r.length(), r.path().size(), "one path cell per column: " + context);
            assertEquals(r.score(), SmithWaterman.align(b, a, scheme).score(), "symmetry: " + context);
            assertEquals(bruteForceBest(a, b, scheme), r.score(), "optimality: " + context);
            if (r.score() > 0) {
                assertTrue(r.alignedA().charAt(0) != '-' && r.alignedB().charAt(0) != '-', context);
                int last = r.length() - 1;
                assertTrue(r.alignedA().charAt(last) != '-' && r.alignedB().charAt(last) != '-', context);
            }
        }
    }

    private static String randomSequence(Random random, String alphabet, int length) {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < length; i++) {
            out.append(alphabet.charAt(random.nextInt(alphabet.length())));
        }
        return out.toString();
    }

    /** Scores the two aligned strings column by column, charging each run of gaps once. */
    private static int rescore(Alignment r, ScoringScheme scheme) {
        int total = 0;
        int runA = 0;
        int runB = 0;
        for (int i = 0; i < r.length(); i++) {
            char x = r.alignedA().charAt(i);
            char y = r.alignedB().charAt(i);
            if (x == '-') {
                total += runA++ == 0 ? scheme.gapOpen() : scheme.gapExtend();
                runB = 0;
            } else if (y == '-') {
                total += runB++ == 0 ? scheme.gapOpen() : scheme.gapExtend();
                runA = 0;
            } else {
                total += scheme.score(x, y);
                runA = 0;
                runB = 0;
            }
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

    /**
     * Global alignment score of two whole strings, written differently from the code under test:
     * d[i][j] is reached either by a substitution or by one whole gap of any length.
     */
    private static int global(String x, String y, ScoringScheme scheme) {
        int[][] d = new int[x.length() + 1][y.length() + 1];
        for (int i = 0; i <= x.length(); i++) {
            for (int j = 0; j <= y.length(); j++) {
                if (i == 0 && j == 0) {
                    continue;
                }
                int best = Integer.MIN_VALUE;
                if (i > 0 && j > 0) {
                    best = d[i - 1][j - 1] + scheme.score(x.charAt(i - 1), y.charAt(j - 1));
                }
                for (int k = 1; k <= i; k++) {
                    best = Math.max(best, d[i - k][j] + scheme.gap(k));
                }
                for (int k = 1; k <= j; k++) {
                    best = Math.max(best, d[i][j - k] + scheme.gap(k));
                }
                d[i][j] = best;
            }
        }
        return d[x.length()][y.length()];
    }
}

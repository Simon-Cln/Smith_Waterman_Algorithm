package sw;

import java.util.Locale;
import java.util.Objects;

/**
 * How an alignment is scored: a substitution rule for pairs of letters, and an affine gap penalty.
 * Penalties are signed. A gap of length {@code k} scores {@code gapOpen + (k - 1) * gapExtend}:
 * {@code gapOpen} is the score of the first gap position, {@code gapExtend} of each following one.
 * With {@code gapOpen == gapExtend} the penalty is linear.
 */
public record ScoringScheme(Substitution substitution, int gapOpen, int gapExtend) {

    public static final int MAX_MAGNITUDE = 1000;
    /** Nucleotide default: match 3, mismatch -3, linear gap -2. */
    public static final ScoringScheme DEFAULT = new ScoringScheme(3, -3, -2);
    /** Protein default: BLOSUM62, gap opening -11, gap extension -1. */
    public static final ScoringScheme PROTEIN = new ScoringScheme(Blosum62.INSTANCE, -11, -1);

    public ScoringScheme {
        Objects.requireNonNull(substitution, "substitution");
        if (gapOpen >= 0) {
            throw new IllegalArgumentException("gap opening must be < 0, got " + gapOpen);
        }
        if (gapExtend >= 0) {
            throw new IllegalArgumentException("gap extension must be < 0, got " + gapExtend);
        }
        if (gapExtend < gapOpen) {
            throw new IllegalArgumentException(
                    "extending a gap (" + gapExtend + ") cannot cost more than opening it (" + gapOpen + ")");
        }
        if (gapOpen < -MAX_MAGNITUDE) {
            throw new IllegalArgumentException("scores must stay within +/-" + MAX_MAGNITUDE);
        }
    }

    /** Match / mismatch scoring with a linear gap penalty. */
    public ScoringScheme(int match, int mismatch, int gap) {
        this(new MatchMismatch(match, mismatch), gap, gap);
    }

    /**
     * Builds a scheme from optional settings, as the command line and the API receive them.
     * {@code gap} sets both gap values; {@code gapOpen} and {@code gapExtend} override it.
     *
     * @param matrix "simple" (default) or "blosum62"
     */
    public static ScoringScheme of(
            String matrix, Integer match, Integer mismatch, Integer gap, Integer gapOpen, Integer gapExtend) {
        String name = matrix == null || matrix.isBlank() ? "simple" : matrix.strip().toLowerCase(Locale.ROOT);
        Integer open = gapOpen != null ? gapOpen : gap;
        Integer extend = gapExtend != null ? gapExtend : gap;
        switch (name) {
            case "simple" -> {
                int o = open != null ? open : DEFAULT.gapOpen();
                MatchMismatch pairs = new MatchMismatch(
                        match != null ? match : 3, mismatch != null ? mismatch : -3);
                return new ScoringScheme(pairs, o, extend != null ? extend : o);
            }
            case "blosum62" -> {
                if (match != null || mismatch != null) {
                    throw new IllegalArgumentException("match and mismatch do not apply to blosum62");
                }
                int o = open != null ? open : PROTEIN.gapOpen();
                return new ScoringScheme(
                        Blosum62.INSTANCE, o, extend != null ? extend : Math.max(PROTEIN.gapExtend(), o));
            }
            default -> throw new IllegalArgumentException(
                    "unknown matrix '" + matrix + "': use simple or blosum62");
        }
    }

    public int score(char a, char b) {
        return substitution.score(a, b);
    }

    /** Score of a gap of the given length (0 for no gap). */
    public int gap(int length) {
        return length <= 0 ? 0 : gapOpen + (length - 1) * gapExtend;
    }
}

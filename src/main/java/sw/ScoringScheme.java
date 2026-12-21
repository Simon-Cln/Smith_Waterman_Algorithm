package sw;

/**
 * Linear scoring scheme: a reward for a match, penalties for a mismatch and for a gap.
 * Penalties are stored as signed values (a gap of -2 costs two points).
 */
public record ScoringScheme(int match, int mismatch, int gap) {

    public static final int MAX_MAGNITUDE = 1000;
    public static final ScoringScheme DEFAULT = new ScoringScheme(3, -3, -2);

    public ScoringScheme {
        if (match <= 0) {
            throw new IllegalArgumentException("match must be > 0, got " + match);
        }
        if (mismatch > 0) {
            throw new IllegalArgumentException("mismatch must be <= 0, got " + mismatch);
        }
        if (gap >= 0) {
            throw new IllegalArgumentException("gap must be < 0, got " + gap);
        }
        if (match > MAX_MAGNITUDE || mismatch < -MAX_MAGNITUDE || gap < -MAX_MAGNITUDE) {
            throw new IllegalArgumentException("scores must stay within +/-" + MAX_MAGNITUDE);
        }
    }

    public int score(char a, char b) {
        return a == b ? match : mismatch;
    }
}

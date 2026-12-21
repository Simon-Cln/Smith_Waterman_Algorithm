package sw;

/** The simplest substitution rule: one reward for equal letters, one penalty for different ones. */
public record MatchMismatch(int match, int mismatch) implements Substitution {

    public MatchMismatch {
        if (match <= 0) {
            throw new IllegalArgumentException("match must be > 0, got " + match);
        }
        if (mismatch > 0) {
            throw new IllegalArgumentException("mismatch must be <= 0, got " + mismatch);
        }
        if (match > ScoringScheme.MAX_MAGNITUDE || mismatch < -ScoringScheme.MAX_MAGNITUDE) {
            throw new IllegalArgumentException("scores must stay within +/-" + ScoringScheme.MAX_MAGNITUDE);
        }
    }

    @Override
    public int score(char a, char b) {
        return a == b ? match : mismatch;
    }

    @Override
    public String name() {
        return "simple";
    }
}

package sw;

/** Normalisation and validation of raw sequence text. */
public final class Sequences {

    private Sequences() {
    }

    /**
     * Removes whitespace, upper-cases, and checks that only letters A-Z remain
     * (covers DNA, RNA and protein alphabets).
     */
    public static String normalize(String raw) {
        if (raw == null) {
            throw new IllegalArgumentException("sequence is missing");
        }
        StringBuilder out = new StringBuilder(raw.length());
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            if (Character.isWhitespace(c)) {
                continue;
            }
            char upper = Character.toUpperCase(c);
            if (upper < 'A' || upper > 'Z') {
                throw new IllegalArgumentException(
                        "invalid character '" + c + "' in sequence: only letters A-Z are allowed");
            }
            out.append(upper);
        }
        return out.toString();
    }
}

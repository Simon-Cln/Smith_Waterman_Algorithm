package sw;

import java.util.Arrays;

/**
 * BLOSUM62 amino-acid substitution matrix (Henikoff and Henikoff, 1992), as distributed by NCBI.
 * A positive score means the two residues replace each other more often than chance in related
 * proteins. Letters outside the table (J, O, U) score as the unknown residue X.
 */
public final class Blosum62 implements Substitution {

    public static final Blosum62 INSTANCE = new Blosum62();

    private static final String LETTERS = "ARNDCQEGHILKMFPSTWYVBZX";

    private static final String[] ROWS = {
        //  A  R  N  D  C  Q  E  G  H  I  L  K  M  F  P  S  T  W  Y  V  B  Z  X
        "   4 -1 -2 -2  0 -1 -1  0 -2 -1 -1 -1 -1 -2 -1  1  0 -3 -2  0 -2 -1  0", // A
        "  -1  5  0 -2 -3  1  0 -2  0 -3 -2  2 -1 -3 -2 -1 -1 -3 -2 -3 -1  0 -1", // R
        "  -2  0  6  1 -3  0  0  0  1 -3 -3  0 -2 -3 -2  1  0 -4 -2 -3  3  0 -1", // N
        "  -2 -2  1  6 -3  0  2 -1 -1 -3 -4 -1 -3 -3 -1  0 -1 -4 -3 -3  4  1 -1", // D
        "   0 -3 -3 -3  9 -3 -4 -3 -3 -1 -1 -3 -1 -2 -3 -1 -1 -2 -2 -1 -3 -3 -2", // C
        "  -1  1  0  0 -3  5  2 -2  0 -3 -2  1  0 -3 -1  0 -1 -2 -1 -2  0  3 -1", // Q
        "  -1  0  0  2 -4  2  5 -2  0 -3 -3  1 -2 -3 -1  0 -1 -3 -2 -2  1  4 -1", // E
        "   0 -2  0 -1 -3 -2 -2  6 -2 -4 -4 -2 -3 -3 -2  0 -2 -2 -3 -3 -1 -2 -1", // G
        "  -2  0  1 -1 -3  0  0 -2  8 -3 -3 -1 -2 -1 -2 -1 -2 -2  2 -3  0  0 -1", // H
        "  -1 -3 -3 -3 -1 -3 -3 -4 -3  4  2 -3  1  0 -3 -2 -1 -3 -1  3 -3 -3 -1", // I
        "  -1 -2 -3 -4 -1 -2 -3 -4 -3  2  4 -2  2  0 -3 -2 -1 -2 -1  1 -4 -3 -1", // L
        "  -1  2  0 -1 -3  1  1 -2 -1 -3 -2  5 -1 -3 -1  0 -1 -3 -2 -2  0  1 -1", // K
        "  -1 -1 -2 -3 -1  0 -2 -3 -2  1  2 -1  5  0 -2 -1 -1 -1 -1  1 -3 -1 -1", // M
        "  -2 -3 -3 -3 -2 -3 -3 -3 -1  0  0 -3  0  6 -4 -2 -2  1  3 -1 -3 -3 -1", // F
        "  -1 -2 -2 -1 -3 -1 -1 -2 -2 -3 -3 -1 -2 -4  7 -1 -1 -4 -3 -2 -2 -1 -2", // P
        "   1 -1  1  0 -1  0  0  0 -1 -2 -2  0 -1 -2 -1  4  1 -3 -2 -2  0  0  0", // S
        "   0 -1  0 -1 -1 -1 -1 -2 -2 -1 -1 -1 -1 -2 -1  1  5 -2 -2  0 -1 -1  0", // T
        "  -3 -3 -4 -4 -2 -2 -3 -2 -2 -3 -2 -3 -1  1 -4 -3 -2 11  2 -3 -4 -3 -2", // W
        "  -2 -2 -2 -3 -2 -1 -2 -3  2 -1 -1 -2 -1  3 -3 -2 -2  2  7 -1 -3 -2 -1", // Y
        "   0 -3 -3 -3 -1 -2 -2 -3 -3  3  1 -2  1 -1 -2 -2  0 -3 -1  4 -3 -2 -1", // V
        "  -2 -1  3  4 -3  0  1 -1  0 -3 -4  0 -3 -3 -2  0 -1 -4 -3 -3  4  1 -1", // B
        "  -1  0  0  1 -3  3  4 -2  0 -3 -3  1 -1 -3 -1  0 -1 -3 -2 -2  1  4 -1", // Z
        "   0 -1 -1 -1 -2 -1 -1 -1 -1 -1 -1 -1 -1 -1 -2  0  0 -2 -1 -1 -1 -1 -1", // X
    };

    private static final int UNKNOWN = LETTERS.indexOf('X');
    private static final int[] INDEX = new int[26];
    private static final int[][] TABLE = new int[LETTERS.length()][LETTERS.length()];

    static {
        Arrays.fill(INDEX, UNKNOWN);
        for (int i = 0; i < LETTERS.length(); i++) {
            INDEX[LETTERS.charAt(i) - 'A'] = i;
            String[] cells = ROWS[i].strip().split("\\s+");
            if (cells.length != LETTERS.length()) {
                throw new ExceptionInInitializerError("BLOSUM62 row " + LETTERS.charAt(i) + " is malformed");
            }
            for (int j = 0; j < cells.length; j++) {
                TABLE[i][j] = Integer.parseInt(cells[j]);
            }
        }
    }

    private Blosum62() {
    }

    @Override
    public int score(char a, char b) {
        return TABLE[index(a)][index(b)];
    }

    @Override
    public String name() {
        return "blosum62";
    }

    private static int index(char c) {
        return c >= 'A' && c <= 'Z' ? INDEX[c - 'A'] : UNKNOWN;
    }
}

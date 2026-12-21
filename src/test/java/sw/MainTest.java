package sw;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MainTest {

    private final ByteArrayOutputStream out = new ByteArrayOutputStream();
    private final ByteArrayOutputStream err = new ByteArrayOutputStream();

    private int run(String... args) {
        return Main.run(args, new PrintStream(out, true, StandardCharsets.UTF_8),
                new PrintStream(err, true, StandardCharsets.UTF_8));
    }

    /** CLI-1 */
    @Test
    void alignPrintsTheThreeLineAlignment() {
        assertEquals(0, run("align", "TGTTACGG", "GGTTGACTA"));

        String text = out.toString(StandardCharsets.UTF_8);
        assertTrue(text.contains("Score: 13"), text);
        assertTrue(text.contains("A[2..6]  GTT-AC" + System.lineSeparator()
                + "         ||| ||" + System.lineSeparator()
                + "B[2..7]  GTTGAC"), text);
    }

    /** CLI-1: the three lines stay aligned when the position labels have different widths. */
    @Test
    void alignmentLinesShareTheSameIndent() {
        assertEquals(0, run("align", "ACGAAAGAGG", "TTCTGTCTGA"));

        String text = out.toString(StandardCharsets.UTF_8);
        assertTrue(text.contains("A[2..4]   C-GA" + System.lineSeparator()
                + "          | ||" + System.lineSeparator()
                + "B[7..10]  CTGA"), text);
    }

    /** CLI-2: every sequence is compared with the next one, and the last one no longer overflows. */
    @Test
    void fileAlignsConsecutivePairs(@TempDir Path dir) throws Exception {
        Path fasta = dir.resolve("three.fasta");
        Files.writeString(fasta, ">x\nGATTACA\n>y\nGATTTACA\n>z\nCCCC\n");

        assertEquals(0, run("file", fasta.toString(), "--match", "2", "--mismatch", "-1", "--gap", "-1"));

        String text = out.toString(StandardCharsets.UTF_8);
        assertTrue(text.contains("== x  vs  y"), text);
        assertTrue(text.contains("== y  vs  z"), text);
        assertTrue(text.contains("Comparisons: 2"), text);
        assertTrue(text.contains("Score: 13"), text);
        assertTrue(text.contains("GA-TTACA"), text);
    }

    /** CLI-4 */
    @Test
    void proteinsUseBlosum62() {
        assertEquals(0, run("align", "HEAGAWGHEE", "PAWHEAE",
                "--matrix", "blosum62", "--gap-open", "-4", "--gap-extend", "-1"));

        String text = out.toString(StandardCharsets.UTF_8);
        assertTrue(text.contains("Score: 25"), text);
        assertTrue(text.contains("AW-HEAE"), text);
        assertTrue(text.contains("similar: 5/7"), text);
        assertEquals(2, run("align", "ACGT", "ACGT", "--matrix", "blosum62", "--match", "2"));
        assertEquals(2, run("align", "ACGT", "ACGT", "--matrix"));
    }

    /** CLI-3 */
    @Test
    void mistakesGiveAnErrorAndANonZeroStatus() {
        assertEquals(2, run("align", "ACGT"));
        assertEquals(2, run("frobnicate"));
        assertEquals(2, run("align", "ACGT", "ACGT", "--gap", "abc"));
        assertEquals(2, run("align", "ACGT", "ACGT", "--gap"));
        assertEquals(1, run("file", "/definitely/not/here.fasta"));
        assertTrue(err.toString(StandardCharsets.UTF_8).contains("file not found"));
    }
}

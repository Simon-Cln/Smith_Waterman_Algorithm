package sw;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.StringReader;
import java.util.List;
import org.junit.jupiter.api.Test;

class FastaParserTest {

    private static List<FastaParser.Entry> parse(String text) throws IOException {
        return FastaParser.parse(new StringReader(text));
    }

    /** FA-1 */
    @Test
    void bundledSampleFileHasTenSequences() throws IOException {
        List<FastaParser.Entry> entries = WebServer.loadSamples();

        assertEquals(10, entries.size());
        assertEquals("random sequence 1 consisting of 10 bases.", entries.get(0).name());
        assertEquals("GTCGATTTGA", entries.get(0).sequence());
        assertEquals("CTACGCCTAC", entries.get(9).sequence());
    }

    /** FA-2: the first version only kept lines of exactly 10 characters. */
    @Test
    void sequencesOfAnyLengthAndSeveralLines() throws IOException {
        List<FastaParser.Entry> entries = parse(">one\nACGT\nacgtac\n\n; a comment\n>two\r\nGG\r\n");

        assertEquals(2, entries.size());
        assertEquals("ACGTACGTAC", entries.get(0).sequence());
        assertEquals("two", entries.get(1).name());
        assertEquals("GG", entries.get(1).sequence());
    }

    /** FA-3 */
    @Test
    void sequenceWithoutHeaderGetsAName() throws IOException {
        List<FastaParser.Entry> entries = parse("ACGT\n");

        assertEquals("sequence 1", entries.get(0).name());
    }

    /** FA-4 */
    @Test
    void headerWithoutSequenceIsAnError() {
        IllegalArgumentException e =
                assertThrows(IllegalArgumentException.class, () -> parse(">one\n>two\nACGT\n"));
        assertTrue(e.getMessage().contains("one"));
        assertThrows(IllegalArgumentException.class, () -> parse(">one\nAC!GT\n"));
    }

    @Test
    void emptyInputGivesNoEntries() throws IOException {
        assertTrue(parse("").isEmpty());
    }
}

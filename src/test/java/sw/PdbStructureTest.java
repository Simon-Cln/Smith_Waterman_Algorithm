package sw;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;
import org.junit.jupiter.api.Test;

class PdbStructureTest {

    static final String SAMPLE = String.join("\n",
            "HEADER    TEST",
            "TITLE     A SMALL                                                               ",
            "TITLE    2 EXAMPLE",
            "MODEL        1",
            "ATOM      1  N   THR A   1      17.047  14.099   3.625  1.00 13.79           N  ",
            "ATOM      2  CA  THR A   1      16.967  12.784   4.338  1.00 10.80           C  ",
            "ATOM      3  N   CYS A   2      15.000  12.000   4.000  1.00 10.00           N  ",
            "ATOM      4  N  ACYS A   2      15.100  12.000   4.000  0.50 10.00           N  ",
            "ATOM      5  N   TRP A   2A     14.000  12.000   4.000  1.00 10.00           N  ",
            "ATOM      6  N   GLY A  10      13.000  12.000   4.000  1.00 10.00           N  ",
            "ATOM      7  N   UNK A  11      12.000  12.000   4.000  1.00 10.00           N  ",
            "TER",
            "ATOM      8  P    DA B   1      11.000  12.000   4.000  1.00 10.00           P  ",
            "ATOM      9  N   LYS C  -1      10.000  12.000   4.000  1.00 10.00           N  ",
            "ATOM     10  N   GLU C   0       9.000  12.000   4.000  1.00 10.00           N  ",
            "HETATM   11  O   HOH A 101       8.000  12.000   4.000  1.00 10.00           O  ",
            "ENDMDL",
            "MODEL        2",
            "ATOM      1  N   ALA A   1      17.047  14.099   3.625  1.00 13.79           N  ",
            "ENDMDL",
            "END");

    /** PDB-1, PDB-2 */
    @Test
    void readsProteinChainsOfTheFirstModel() {
        PdbStructure s = PdbStructure.parse("1TST", SAMPLE);

        assertEquals("A SMALL EXAMPLE", s.title());
        assertEquals(2, s.chains().size());
        assertEquals("A", s.chains().get(0).id());
        assertEquals("TCWGX", s.chains().get(0).sequence());
        assertEquals(List.of(1, 2, 2, 10, 11), s.chains().get(0).residueNumbers());
        assertEquals("C", s.chains().get(1).id());
        assertEquals("KE", s.chains().get(1).sequence());
        assertEquals(List.of(-1, 0), s.chains().get(1).residueNumbers());
    }

    /** PDB-3 */
    @Test
    void aFileWithoutProteinIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> PdbStructure.parse("1TST", "HEADER\nEND\n"));
    }

    /** PDB-4 */
    @Test
    void identifiersAreChecked() {
        assertEquals("1CRN", StructureSource.normalizeId(" 1crn "));
        assertThrows(IllegalArgumentException.class, () -> StructureSource.normalizeId("CRN1"));
        assertThrows(IllegalArgumentException.class, () -> StructureSource.normalizeId("1CRN/../x"));
        assertThrows(IllegalArgumentException.class, () -> StructureSource.normalizeId(null));
    }
}

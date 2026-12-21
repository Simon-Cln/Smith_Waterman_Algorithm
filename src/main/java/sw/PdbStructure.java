package sw;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The parts of a PDB-format file that matter here: the protein chains, with the sequence
 * actually present in the 3D model and the residue number of each letter.
 */
public record PdbStructure(String id, String title, List<Chain> chains, String text) {

    /**
     * @param id             chain identifier, as in the file
     * @param sequence       one letter per residue that has coordinates
     * @param residueNumbers residue number of each letter of {@code sequence}
     */
    public record Chain(String id, String sequence, List<Integer> residueNumbers) {
    }

    private static final Map<String, Character> ONE_LETTER = Map.ofEntries(
            Map.entry("ALA", 'A'), Map.entry("ARG", 'R'), Map.entry("ASN", 'N'), Map.entry("ASP", 'D'),
            Map.entry("CYS", 'C'), Map.entry("GLN", 'Q'), Map.entry("GLU", 'E'), Map.entry("GLY", 'G'),
            Map.entry("HIS", 'H'), Map.entry("ILE", 'I'), Map.entry("LEU", 'L'), Map.entry("LYS", 'K'),
            Map.entry("MET", 'M'), Map.entry("PHE", 'F'), Map.entry("PRO", 'P'), Map.entry("SER", 'S'),
            Map.entry("THR", 'T'), Map.entry("TRP", 'W'), Map.entry("TYR", 'Y'), Map.entry("VAL", 'V'),
            Map.entry("SEC", 'U'), Map.entry("PYL", 'O'), Map.entry("ASX", 'B'), Map.entry("GLX", 'Z'));

    /**
     * Reads the ATOM records of the first model. Residues without coordinates are absent from the
     * file and therefore from the sequences; nucleic-acid chains are left out.
     */
    public static PdbStructure parse(String id, String text) {
        StringBuilder title = new StringBuilder();
        Map<String, StringBuilder> sequences = new LinkedHashMap<>();
        Map<String, List<Integer>> numbers = new LinkedHashMap<>();
        Map<String, String> lastResidue = new LinkedHashMap<>();

        for (String line : text.split("\\R")) {
            if (line.startsWith("ENDMDL")) {
                break;
            }
            if (line.startsWith("TITLE") && line.length() > 10) {
                title.append(title.isEmpty() ? "" : " ").append(line.substring(10, Math.min(line.length(), 80)).strip());
            }
            if (!line.startsWith("ATOM  ") || line.length() < 27) {
                continue;
            }
            String name = line.substring(17, 20).strip();
            if (name.length() < 3) {
                continue; // nucleotides are named with one or two letters
            }
            String chain = line.substring(21, 22).strip();
            String residueKey = line.substring(22, 27);
            if (residueKey.equals(lastResidue.get(chain))) {
                continue;
            }
            int number;
            try {
                number = Integer.parseInt(line.substring(22, 26).strip());
            } catch (NumberFormatException e) {
                continue;
            }
            lastResidue.put(chain, residueKey);
            sequences.computeIfAbsent(chain, k -> new StringBuilder()).append(ONE_LETTER.getOrDefault(name, 'X'));
            numbers.computeIfAbsent(chain, k -> new ArrayList<>()).add(number);
        }

        List<Chain> chains = new ArrayList<>();
        sequences.forEach((chain, sequence) ->
                chains.add(new Chain(chain, sequence.toString(), List.copyOf(numbers.get(chain)))));
        if (chains.isEmpty()) {
            throw new IllegalArgumentException("no protein chain found in '" + id + "'");
        }
        return new PdbStructure(id, title.toString(), List.copyOf(chains), text);
    }
}

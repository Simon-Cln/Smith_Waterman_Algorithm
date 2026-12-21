package sw;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.Reader;
import java.util.ArrayList;
import java.util.List;

/** Minimal FASTA reader: '>' headers, multi-line sequences, blank lines and ';' comments ignored. */
public final class FastaParser {

    public record Entry(String name, String sequence) {
    }

    private FastaParser() {
    }

    public static List<Entry> parse(Reader source) throws IOException {
        List<Entry> entries = new ArrayList<>();
        String name = null;
        StringBuilder sequence = new StringBuilder();
        BufferedReader reader = new BufferedReader(source);
        String line;
        while ((line = reader.readLine()) != null) {
            line = line.strip();
            if (line.isEmpty() || line.startsWith(";")) {
                continue;
            }
            if (line.startsWith(">")) {
                flush(entries, name, sequence);
                name = line.substring(1).strip();
                sequence.setLength(0);
            } else {
                if (name == null) {
                    name = "sequence " + (entries.size() + 1);
                }
                sequence.append(Sequences.normalize(line));
            }
        }
        flush(entries, name, sequence);
        return entries;
    }

    private static void flush(List<Entry> entries, String name, StringBuilder sequence) {
        if (name == null) {
            return;
        }
        if (sequence.isEmpty()) {
            throw new IllegalArgumentException("FASTA header without sequence: '" + name + "'");
        }
        entries.add(new Entry(name, sequence.toString()));
    }
}

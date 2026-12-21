package sw;

import java.io.IOException;
import java.io.PrintStream;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Command-line entry point. */
public final class Main {

    private static final String USAGE = """
            Usage:
              serve [--port N]                  start the web UI (default command, port 8080)
              align <seqA> <seqB> [scoring]     align two sequences given on the command line
              file <fasta> [scoring]            align each sequence of a FASTA file with the next one

            Scoring options:
              --matrix simple|blosum62          simple (default) for DNA, blosum62 for proteins
              --match N  --mismatch N           simple matrix only (defaults 3 and -3)
              --gap N                           score of every gap position (simple default -2)
              --gap-open N  --gap-extend N      first and following gap positions (blosum62 defaults -11 and -1)
            """;

    private Main() {
    }

    public static void main(String[] args) {
        int status = run(args, System.out, System.err);
        if (status != 0) {
            System.exit(status);
        }
    }

    /** Runs a command and returns the exit status; {@code serve} returns once the server is started. */
    static int run(String[] args, PrintStream out, PrintStream err) {
        try {
            List<String> positional = new ArrayList<>();
            String matrix = null;
            Integer match = null;
            Integer mismatch = null;
            Integer gap = null;
            Integer gapOpen = null;
            Integer gapExtend = null;
            int port = 8080;
            for (int i = 0; i < args.length; i++) {
                switch (args[i]) {
                    case "--match" -> match = intOption(args, ++i);
                    case "--mismatch" -> mismatch = intOption(args, ++i);
                    case "--gap" -> gap = intOption(args, ++i);
                    case "--gap-open" -> gapOpen = intOption(args, ++i);
                    case "--gap-extend" -> gapExtend = intOption(args, ++i);
                    case "--matrix" -> {
                        if (++i >= args.length) {
                            throw new IllegalArgumentException("--matrix needs a value");
                        }
                        matrix = args[i];
                    }
                    case "--port" -> port = intOption(args, ++i);
                    case "-h", "--help" -> {
                        out.print(USAGE);
                        return 0;
                    }
                    default -> positional.add(args[i]);
                }
            }
            ScoringScheme scheme = ScoringScheme.of(matrix, match, mismatch, gap, gapOpen, gapExtend);
            String command = positional.isEmpty() ? "serve" : positional.get(0);

            switch (command) {
                case "serve" -> {
                    expectArguments(positional, 0);
                    WebServer server = new WebServer(port);
                    server.start();
                    out.println("Smith-Waterman UI: http://localhost:" + server.port() + "  (Ctrl+C to stop)");
                }
                case "align" -> {
                    expectArguments(positional, 2);
                    print(out, SmithWaterman.align(positional.get(1), positional.get(2), scheme));
                }
                case "file" -> {
                    expectArguments(positional, 1);
                    alignFile(Path.of(positional.get(1)), scheme, out);
                }
                default -> throw new IllegalArgumentException("unknown command '" + command + "'");
            }
            return 0;
        } catch (IllegalArgumentException e) {
            err.println("Error: " + e.getMessage());
            err.print(USAGE);
            return 2;
        } catch (NoSuchFileException e) {
            err.println("Error: file not found: " + e.getFile());
            return 1;
        } catch (IOException e) {
            err.println("Error: " + e.getMessage());
            return 1;
        }
    }

    private static void alignFile(Path file, ScoringScheme scheme, PrintStream out) throws IOException {
        List<FastaParser.Entry> entries;
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            entries = FastaParser.parse(reader);
        }
        if (entries.size() < 2) {
            throw new IllegalArgumentException("need at least two sequences, found " + entries.size());
        }
        for (int i = 0; i + 1 < entries.size(); i++) {
            out.println("== " + entries.get(i).name() + "  vs  " + entries.get(i + 1).name());
            print(out, SmithWaterman.align(entries.get(i).sequence(), entries.get(i + 1).sequence(), scheme));
            out.println();
        }
        out.println("Comparisons: " + (entries.size() - 1));
    }

    static void print(PrintStream out, Alignment r) {
        out.println("Score: " + r.score());
        if (r.score() == 0) {
            out.println("No local alignment.");
            return;
        }
        String labelA = "A[" + (r.startA() + 1) + ".." + r.endA() + "]";
        String labelB = "B[" + (r.startB() + 1) + ".." + r.endB() + "]";
        int width = Math.max(labelA.length(), labelB.length()) + 2;
        out.println(pad(labelA, width) + r.alignedA());
        out.println(pad("", width) + r.midline());
        out.println(pad(labelB, width) + r.alignedB());
        String similar = r.scheme().substitution() instanceof MatchMismatch
                ? "" : ", similar: " + r.positives() + "/" + r.length();
        out.println("Identity: " + r.matches() + "/" + r.length() + similar + ", gaps: " + r.gaps());
    }

    private static String pad(String text, int width) {
        return text + " ".repeat(width - text.length());
    }

    private static void expectArguments(List<String> positional, int count) {
        int actual = Math.max(0, positional.size() - 1);
        if (actual != count) {
            throw new IllegalArgumentException("expected " + count + " argument(s), got " + actual);
        }
    }

    private static int intOption(String[] args, int index) {
        String name = args[index - 1];
        if (index >= args.length) {
            throw new IllegalArgumentException(name + " needs a value");
        }
        try {
            return Integer.parseInt(args[index]);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(name + " must be an integer, got '" + args[index] + "'");
        }
    }
}

package sw;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.regex.Pattern;

/** Where 3D structures come from. */
public interface StructureSource {

    /** A PDB identifier: a digit followed by three letters or digits. */
    Pattern PDB_ID = Pattern.compile("[0-9][A-Za-z0-9]{3}");

    /**
     * Returns the PDB-format text of an entry.
     *
     * @param id a valid, upper-case PDB identifier
     * @throws IllegalArgumentException when the entry does not exist
     * @throws IOException              when the source cannot be reached
     */
    String fetch(String id) throws IOException;

    /** Checks and upper-cases an identifier typed by a user. */
    static String normalizeId(String raw) {
        String id = raw == null ? "" : raw.strip();
        if (!PDB_ID.matcher(id).matches()) {
            throw new IllegalArgumentException(
                    "a PDB identifier is one digit followed by three letters or digits, such as 1CRN");
        }
        return id.toUpperCase();
    }

    /** The RCSB Protein Data Bank file service. Only the identifier is sent. */
    static StructureSource rcsb() {
        HttpClient client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build();
        int limit = 16 * 1024 * 1024;
        return id -> {
            if (!PDB_ID.matcher(id).matches()) {
                throw new IllegalArgumentException("invalid PDB identifier");
            }
            HttpRequest request = HttpRequest.newBuilder(URI.create("https://files.rcsb.org/download/" + id + ".pdb"))
                    .timeout(Duration.ofSeconds(20))
                    .header("User-Agent", "smith-waterman-demo")
                    .build();
            HttpResponse<InputStream> response;
            try {
                response = client.send(request, HttpResponse.BodyHandlers.ofInputStream());
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IOException("interrupted while contacting the Protein Data Bank", e);
            }
            try (InputStream body = response.body()) {
                if (response.statusCode() == 404) {
                    throw new IllegalArgumentException("the Protein Data Bank has no PDB-format file for '" + id
                            + "' (unknown entry, or one too large for that format)");
                }
                if (response.statusCode() != 200) {
                    throw new IOException("the Protein Data Bank answered with status " + response.statusCode());
                }
                byte[] bytes = body.readNBytes(limit + 1);
                if (bytes.length > limit) {
                    throw new IllegalArgumentException("structure '" + id + "' is too large to display");
                }
                return new String(bytes, StandardCharsets.UTF_8);
            }
        };
    }
}

package sw;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Small local web UI, built on the JDK's own HTTP server (no dependency).
 * Listens on the loopback interface only.
 */
public final class WebServer {

    /** Longest sequence the API accepts. */
    public static final int MAX_LENGTH = 1000;
    /** The matrix is only sent back when both sequences are at most this long. */
    public static final int MAX_MATRIX_SIDE = 100;
    private static final int MAX_BODY_BYTES = 16 * 1024;

    private static final int CACHED_STRUCTURES = 8;
    private static final Pattern STATIC_NAME = Pattern.compile("/[a-z0-9-]+\\.[a-z]+");
    private static final Map<String, String> CONTENT_TYPES = Map.of(
            "html", "text/html; charset=utf-8",
            "js", "text/javascript; charset=utf-8",
            "css", "text/css; charset=utf-8");

    private final HttpServer server;
    private final StructureSource structures;
    private final Map<String, PdbStructure> structureCache = Collections.synchronizedMap(
            new LinkedHashMap<>(16, 0.75f, true) {
                private static final long serialVersionUID = 1L;

                @Override
                protected boolean removeEldestEntry(Map.Entry<String, PdbStructure> eldest) {
                    return size() > CACHED_STRUCTURES;
                }
            });

    public WebServer(int port) throws IOException {
        this(port, StructureSource.rcsb());
    }

    public WebServer(int port, StructureSource structures) throws IOException {
        this.structures = structures;
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), port), 0);
        server.createContext("/", guarded(this::index));
        server.createContext("/api/samples", guarded(this::samples));
        server.createContext("/api/align", guarded(this::align));
        server.createContext("/api/structure", guarded(this::structure));
    }

    public void start() {
        server.start();
    }

    public void stop() {
        server.stop(0);
    }

    public int port() {
        return server.getAddress().getPort();
    }

    /** Serves the page and its files: flat names only, so nothing outside /web can be reached. */
    private void index(HttpExchange exchange) throws IOException {
        String path = exchange.getRequestURI().getPath();
        String name = path.equals("/") ? "/index.html" : path;
        String type = STATIC_NAME.matcher(name).matches() ? CONTENT_TYPES.get(name.substring(name.lastIndexOf('.') + 1)) : null;
        if (type == null) {
            sendError(exchange, 404, "not found");
            return;
        }
        requireMethod(exchange, "GET");
        try (InputStream file = WebServer.class.getResourceAsStream("/web" + name)) {
            if (file == null) {
                sendError(exchange, 404, "not found");
                return;
            }
            send(exchange, 200, type, file.readAllBytes());
        }
    }

    private void samples(HttpExchange exchange) throws IOException {
        requireMethod(exchange, "GET");
        StringBuilder json = new StringBuilder("[");
        List<FastaParser.Entry> entries = loadSamples();
        for (int i = 0; i < entries.size(); i++) {
            FastaParser.Entry entry = entries.get(i);
            if (i > 0) {
                json.append(',');
            }
            json.append("{\"name\":").append(quote(entry.name()))
                    .append(",\"sequence\":").append(quote(entry.sequence())).append('}');
        }
        sendJson(exchange, 200, json.append(']').toString());
    }

    private void align(HttpExchange exchange) throws IOException {
        requireMethod(exchange, "POST");
        Map<String, String> form = readForm(exchange);
        String a = sequenceParam(form, "a");
        String b = sequenceParam(form, "b");
        ScoringScheme scheme = ScoringScheme.of(
                form.get("scoring"),
                intParam(form, "match"),
                intParam(form, "mismatch"),
                intParam(form, "gap"),
                intParam(form, "gapOpen"),
                intParam(form, "gapExtend"));
        sendJson(exchange, 200, toJson(SmithWaterman.align(a, b, scheme)));
    }

    private void structure(HttpExchange exchange) throws IOException {
        requireMethod(exchange, "GET");
        String id = StructureSource.normalizeId(parseForm(exchange.getRequestURI().getRawQuery()).get("id"));
        PdbStructure found = structureCache.get(id);
        if (found == null) {
            String text;
            try {
                text = structures.fetch(id);
            } catch (IOException e) {
                throw new Upstream("could not reach the Protein Data Bank: " + e.getMessage());
            }
            found = PdbStructure.parse(id, text);
            structureCache.put(id, found);
        }
        StringBuilder json = new StringBuilder(found.text().length() + 1024);
        json.append("{\"id\":").append(quote(found.id()))
                .append(",\"title\":").append(quote(found.title()))
                .append(",\"chains\":[");
        for (int i = 0; i < found.chains().size(); i++) {
            PdbStructure.Chain chain = found.chains().get(i);
            json.append(i > 0 ? "," : "")
                    .append("{\"id\":").append(quote(chain.id()))
                    .append(",\"sequence\":").append(quote(chain.sequence()))
                    .append(",\"residues\":").append(chain.residueNumbers().toString().replace(" ", ""))
                    .append('}');
        }
        json.append("],\"pdb\":").append(quote(found.text())).append('}');
        sendJson(exchange, 200, json.toString());
    }

    static List<FastaParser.Entry> loadSamples() throws IOException {
        try (InputStream data = WebServer.class.getResourceAsStream("/DNA_data.txt")) {
            if (data == null) {
                return List.of();
            }
            return FastaParser.parse(new InputStreamReader(data, StandardCharsets.UTF_8));
        }
    }

    static String toJson(Alignment r) {
        StringBuilder json = new StringBuilder(256);
        json.append("{\"a\":").append(quote(r.a()))
                .append(",\"b\":").append(quote(r.b()))
                .append(",\"scoring\":").append(quote(r.scheme().substitution().name()))
                .append(",\"gapOpen\":").append(r.scheme().gapOpen())
                .append(",\"gapExtend\":").append(r.scheme().gapExtend())
                .append(",\"score\":").append(r.score())
                .append(",\"midline\":").append(quote(r.midline()))
                .append(",\"positives\":").append(r.positives())
                .append(",\"alignedA\":").append(quote(r.alignedA()))
                .append(",\"alignedB\":").append(quote(r.alignedB()))
                .append(",\"startA\":").append(r.startA())
                .append(",\"endA\":").append(r.endA())
                .append(",\"startB\":").append(r.startB())
                .append(",\"endB\":").append(r.endB())
                .append(",\"matches\":").append(r.matches())
                .append(",\"gaps\":").append(r.gaps())
                .append(",\"path\":[");
        for (int k = 0; k < r.path().size(); k++) {
            int[] cell = r.path().get(k);
            json.append(k > 0 ? "," : "").append('[').append(cell[0]).append(',').append(cell[1]).append(']');
        }
        json.append(']');
        if (r.a().length() > MAX_MATRIX_SIDE || r.b().length() > MAX_MATRIX_SIDE) {
            json.append(",\"matrix\":null");
        } else {
            // "pair" is the substitution score of each cell; "gapA" and "gapB" are Gotoh's E and F.
            int rows = r.a().length();
            int cols = r.b().length();
            appendGrid(json, "matrix", rows, cols, (i, j) -> r.matrix()[i][j]);
            appendGrid(json, "gapA", rows, cols, (i, j) -> i == 0 || j == 0 ? 0 : r.gapInA()[i][j]);
            appendGrid(json, "gapB", rows, cols, (i, j) -> i == 0 || j == 0 ? 0 : r.gapInB()[i][j]);
            appendGrid(json, "pair", rows, cols, (i, j) ->
                    i == 0 || j == 0 ? 0 : r.scheme().score(r.a().charAt(i - 1), r.b().charAt(j - 1)));
        }
        return json.append('}').toString();
    }

    private static void appendGrid(
            StringBuilder json, String name, int rows, int cols, java.util.function.IntBinaryOperator cell) {
        json.append(",\"").append(name).append("\":[");
        for (int i = 0; i <= rows; i++) {
            json.append(i > 0 ? "," : "").append('[');
            for (int j = 0; j <= cols; j++) {
                json.append(j > 0 ? "," : "").append(cell.applyAsInt(i, j));
            }
            json.append(']');
        }
        json.append(']');
    }

    private static String sequenceParam(Map<String, String> form, String key) {
        String value = Sequences.normalize(form.get(key));
        if (value.isEmpty()) {
            throw new IllegalArgumentException("sequence '" + key + "' is empty");
        }
        if (value.length() > MAX_LENGTH) {
            throw new IllegalArgumentException(
                    "sequence '" + key + "' is too long: " + value.length() + " > " + MAX_LENGTH);
        }
        return value;
    }

    private static Integer intParam(Map<String, String> form, String key) {
        String value = form.get(key);
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return Integer.parseInt(value.strip());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("'" + key + "' must be an integer");
        }
    }

    private static Map<String, String> readForm(HttpExchange exchange) throws IOException {
        byte[] body = exchange.getRequestBody().readNBytes(MAX_BODY_BYTES + 1);
        if (body.length > MAX_BODY_BYTES) {
            throw new IllegalArgumentException("request body is too large");
        }
        return parseForm(new String(body, StandardCharsets.UTF_8));
    }

    private static Map<String, String> parseForm(String encoded) {
        Map<String, String> form = new HashMap<>();
        if (encoded == null) {
            return form;
        }
        for (String pair : encoded.split("&")) {
            if (pair.isEmpty()) {
                continue;
            }
            int eq = pair.indexOf('=');
            String key = eq < 0 ? pair : pair.substring(0, eq);
            String value = eq < 0 ? "" : pair.substring(eq + 1);
            form.put(URLDecoder.decode(key, StandardCharsets.UTF_8),
                    URLDecoder.decode(value, StandardCharsets.UTF_8));
        }
        return form;
    }

    static String quote(String text) {
        StringBuilder out = new StringBuilder(text.length() + 2).append('"');
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            switch (c) {
                case '"' -> out.append("\\\"");
                case '\\' -> out.append("\\\\");
                case '\n' -> out.append("\\n");
                case '\r' -> out.append("\\r");
                case '\t' -> out.append("\\t");
                default -> {
                    if (c < 0x20 || c == '<' || c == '>' || c == '&') {
                        out.append(String.format("\\u%04x", (int) c));
                    } else {
                        out.append(c);
                    }
                }
            }
        }
        return out.append('"').toString();
    }

    private static void requireMethod(HttpExchange exchange, String method) {
        if (!exchange.getRequestMethod().equals(method)) {
            throw new MethodNotAllowed(method);
        }
    }

    private static final class MethodNotAllowed extends RuntimeException {
        private static final long serialVersionUID = 1L;
        final String allowed;

        MethodNotAllowed(String allowed) {
            this.allowed = allowed;
        }
    }

    /** A service this server depends on failed. */
    private static final class Upstream extends RuntimeException {
        private static final long serialVersionUID = 1L;

        Upstream(String message) {
            super(message);
        }
    }

    /** Turns exceptions into HTTP errors and always closes the exchange. */
    private static HttpHandler guarded(HttpHandler handler) {
        return exchange -> {
            try (exchange) {
                try {
                    handler.handle(exchange);
                } catch (MethodNotAllowed e) {
                    exchange.getResponseHeaders().set("Allow", e.allowed);
                    sendError(exchange, 405, "method not allowed");
                } catch (Upstream e) {
                    sendError(exchange, 502, e.getMessage());
                } catch (IllegalArgumentException e) {
                    sendError(exchange, 400, e.getMessage());
                } catch (RuntimeException e) {
                    sendError(exchange, 500, "internal error");
                }
            }
        };
    }

    private static void sendError(HttpExchange exchange, int status, String message) throws IOException {
        sendJson(exchange, status, "{\"error\":" + quote(String.valueOf(message)) + "}");
    }

    private static void sendJson(HttpExchange exchange, int status, String json) throws IOException {
        send(exchange, status, "application/json; charset=utf-8", json.getBytes(StandardCharsets.UTF_8));
    }

    private static void send(HttpExchange exchange, int status, String type, byte[] body) throws IOException {
        exchange.getResponseHeaders().set("Content-Type", type);
        exchange.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
        exchange.getResponseHeaders().set("Cache-Control", "no-store");
        exchange.sendResponseHeaders(status, body.length);
        exchange.getResponseBody().write(body);
    }
}
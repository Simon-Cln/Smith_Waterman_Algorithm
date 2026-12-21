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
import java.util.HashMap;
import java.util.List;
import java.util.Map;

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

    private final HttpServer server;

    public WebServer(int port) throws IOException {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), port), 0);
        server.createContext("/", guarded(this::index));
        server.createContext("/api/samples", guarded(this::samples));
        server.createContext("/api/align", guarded(this::align));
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

    private void index(HttpExchange exchange) throws IOException {
        String path = exchange.getRequestURI().getPath();
        if (!path.equals("/") && !path.equals("/index.html")) {
            sendError(exchange, 404, "not found");
            return;
        }
        requireMethod(exchange, "GET");
        try (InputStream page = WebServer.class.getResourceAsStream("/web/index.html")) {
            if (page == null) {
                throw new IllegalStateException("index.html is missing from the classpath");
            }
            send(exchange, 200, "text/html; charset=utf-8", page.readAllBytes());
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
        ScoringScheme scheme = new ScoringScheme(
                intParam(form, "match", ScoringScheme.DEFAULT.match()),
                intParam(form, "mismatch", ScoringScheme.DEFAULT.mismatch()),
                intParam(form, "gap", ScoringScheme.DEFAULT.gap()));
        sendJson(exchange, 200, toJson(SmithWaterman.align(a, b, scheme)));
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
                .append(",\"score\":").append(r.score())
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
        json.append("],\"matrix\":");
        if (r.a().length() > MAX_MATRIX_SIDE || r.b().length() > MAX_MATRIX_SIDE) {
            json.append("null");
        } else {
            json.append('[');
            for (int i = 0; i < r.matrix().length; i++) {
                json.append(i > 0 ? "," : "").append('[');
                for (int j = 0; j < r.matrix()[i].length; j++) {
                    json.append(j > 0 ? "," : "").append(r.matrix()[i][j]);
                }
                json.append(']');
            }
            json.append(']');
        }
        return json.append('}').toString();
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

    private static int intParam(Map<String, String> form, String key, int fallback) {
        String value = form.get(key);
        if (value == null || value.isBlank()) {
            return fallback;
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
        Map<String, String> form = new HashMap<>();
        for (String pair : new String(body, StandardCharsets.UTF_8).split("&")) {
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

    /** Turns exceptions into HTTP errors and always closes the exchange. */
    private static HttpHandler guarded(HttpHandler handler) {
        return exchange -> {
            try (exchange) {
                try {
                    handler.handle(exchange);
                } catch (MethodNotAllowed e) {
                    exchange.getResponseHeaders().set("Allow", e.allowed);
                    sendError(exchange, 405, "method not allowed");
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
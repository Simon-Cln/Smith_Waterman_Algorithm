package sw;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class WebServerTest {

    private static WebServer server;
    private static final HttpClient CLIENT = HttpClient.newHttpClient();

    @BeforeAll
    static void start() throws IOException {
        server = new WebServer(0);
        server.start();
    }

    @AfterAll
    static void stop() {
        server.stop();
    }

    private static HttpResponse<String> get(String path) throws Exception {
        return CLIENT.send(HttpRequest.newBuilder(uri(path)).build(), HttpResponse.BodyHandlers.ofString());
    }

    private static HttpResponse<String> post(String path, String form) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(uri(path))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(form))
                .build();
        return CLIENT.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private static URI uri(String path) {
        return URI.create("http://127.0.0.1:" + server.port() + path);
    }

    /** UI-1 */
    @Test
    void servesThePage() throws Exception {
        HttpResponse<String> response = get("/");

        assertEquals(200, response.statusCode());
        assertTrue(response.body().contains("<title>Smith-Waterman"));
        assertEquals(404, get("/nope").statusCode());
    }

    /** UI-2 */
    @Test
    void alignsThroughTheApi() throws Exception {
        HttpResponse<String> response = post("/api/align", "a=tgttacgg&b=GGTTGACTA&match=3&mismatch=-3&gap=-2");

        assertEquals(200, response.statusCode());
        String body = response.body();
        assertTrue(body.contains("\"score\":13"), body);
        assertTrue(body.contains("\"alignedA\":\"GTT-AC\""), body);
        assertTrue(body.contains("\"alignedB\":\"GTTGAC\""), body);
        assertTrue(body.contains("\"path\":[[2,2],[3,3],[4,4],[4,5],[5,6],[6,7]]"), body);
        assertTrue(body.contains("\"matrix\":[[0,0,0,0,0,0,0,0,0,0],"), body);
    }

    /** UI-2: scoring defaults apply when the parameters are left out. */
    @Test
    void scoringParametersAreOptional() throws Exception {
        assertTrue(post("/api/align", "a=TGTTACGG&b=GGTTGACTA").body().contains("\"score\":13"));
    }

    /** UI-3 */
    @Test
    void badRequestsGetA400WithAMessage() throws Exception {
        assertError(post("/api/align", "a=ACGT"), "missing");
        assertError(post("/api/align", "a=ACGT&b="), "empty");
        assertError(post("/api/align", "a=AC9T&b=ACGT"), "invalid character");
        assertError(post("/api/align", "a=ACGT&b=ACGT&gap=2"), "gap");
        assertError(post("/api/align", "a=ACGT&b=ACGT&match=x"), "integer");
        assertError(post("/api/align", "a=" + "A".repeat(WebServer.MAX_LENGTH + 1) + "&b=ACGT"), "too long");
        assertEquals(405, get("/api/align").statusCode());
    }

    /** UI-4 */
    @Test
    void matrixIsLeftOutForLongSequences() throws Exception {
        String body = post("/api/align", "a=" + "ACGT".repeat(30) + "&b=ACGT").body();

        assertTrue(body.contains("\"score\":12"), body);
        assertTrue(body.contains("\"matrix\":null"), body);
    }

    /** UI-5 */
    @Test
    void listsTheSampleSequences() throws Exception {
        HttpResponse<String> response = get("/api/samples");

        assertEquals(200, response.statusCode());
        assertTrue(response.body().contains("\"sequence\":\"GTCGATTTGA\""));
    }

    @Test
    void jsonStringsAreEscaped() {
        assertEquals("\"a\\\"b\\\\c\\u003cd\\n\"", WebServer.quote("a\"b\\c<d\n"));
    }

    private static void assertError(HttpResponse<String> response, String expected) {
        assertEquals(400, response.statusCode(), response.body());
        assertTrue(response.body().contains("\"error\":") && response.body().contains(expected), response.body());
    }
}

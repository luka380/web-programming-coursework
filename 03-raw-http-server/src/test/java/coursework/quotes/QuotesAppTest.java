package coursework.quotes;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.BufferedInputStream;
import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

/** Runs both services and talks to them over TCP. */
@Timeout(60)
class QuotesAppTest {
    private final ObjectMapper mapper = new ObjectMapper();
    private int quotesPort;
    private int quoteOfTheDayPort;
    private HttpServer quotes;
    private HttpServer quoteOfTheDay;

    @BeforeEach
    void startServers() throws IOException {
        try (ServerSocket first = new ServerSocket(0); ServerSocket second = new ServerSocket(0)) {
            quotesPort = first.getLocalPort();
            quoteOfTheDayPort = second.getLocalPort();
        }
        quotes = new HttpServer(quotesPort, new QuoteService(quoteOfTheDayPort));
        quoteOfTheDay = new HttpServer(quoteOfTheDayPort, new QuoteOfTheDayService(quotesPort));
        quotes.start();
        quoteOfTheDay.start();
    }

    @AfterEach
    void stopServers() throws IOException {
        quotes.stop();
        quoteOfTheDay.stop();
    }

    @Test
    void servesThePage() throws IOException {
        HttpResponse response = get("/quotes");

        assertEquals(200, response.status());
        assertTrue(response.header("Content-Type").startsWith("text/html"));
        assertTrue(response.body().contains("Quote of the day"));
        assertEquals(200, get("/quotes?from=bookmark").status());
    }

    @Test
    void savesQuotesAndPicksOneForTheDay() throws IOException {
        assertEquals("No quote found", pageData().get("quoteOfTheDay").asText());
        assertEquals(404, HttpClient.send(quoteOfTheDayPort, new HttpRequest("GET", "/quote-of-the-day")).status());

        HttpResponse saved = save("{\"author\": \"Ivo Andrić\", \"quote\": \"Čudo\"}");

        assertEquals(303, saved.status());
        assertEquals("/quotes", saved.header("Location"));
        assertEquals("Ivo Andrić: Čudo", pageData().get("quoteOfTheDay").asText());
        assertEquals("Ivo Andrić", pageData().get("quotes").get(0).get("author").asText());
    }

    @Test
    void keepsTheQuoteOfTheDayForFiveRequests() throws IOException {
        for (int i = 0; i < 100; i++) {
            save("{\"author\": \"a\", \"quote\": \"" + i + "\"}");
        }
        List<String> picks = new ArrayList<>();
        for (int i = 0; i < 10 * QuoteOfTheDayService.REQUESTS_PER_QUOTE; i++) {
            picks.add(pageData().get("quoteOfTheDay").asText());
        }

        for (int i = 0; i < picks.size(); i++) {
            assertEquals(picks.get(i - i % QuoteOfTheDayService.REQUESTS_PER_QUOTE), picks.get(i));
        }
        assertTrue(picks.stream().distinct().count() > 1, "A new quote should be chosen every five requests");
    }

    @Test
    void refusesInvalidQuotes() throws IOException {
        for (String body : List.of("", "{", "null", "[]", "{\"author\": \" \", \"quote\": \"x\"}",
                "{\"author\": \"a\"}", "{\"author\": {}, \"quote\": \"x\"}",
                "{\"author\": \"" + "a".repeat(101) + "\", \"quote\": \"x\"}",
                "{\"author\": \"a\", \"quote\": \"" + "x".repeat(501) + "\"}")) {
            HttpResponse response = save(body);
            assertEquals(400, response.status(), body);
            assertFalse(response.body().isBlank());
        }
        assertEquals(0, pageData().get("quotes").size());
    }

    @Test
    void refusesQuotesFromOtherWebsites() throws IOException {
        // Browsers let any website send text/plain, but ask for permission before sending JSON.
        String body = "{\"author\": \"a\", \"quote\": \"b\"}";
        assertEquals(415, sendRaw("POST /save-quote HTTP/1.1\r\nContent-Type: text/plain\r\n"
                + "Content-Length: " + body.length() + "\r\n\r\n" + body).status());
    }

    @Test
    void staysAvailableWithTheMaximumNumberOfLongQuotes() throws IOException {
        String quote = "ж".repeat(500);
        for (int i = 0; i <= QuoteService.MAX_QUOTES; i++) {
            save("{\"author\": \"" + i + "\", \"quote\": \"" + quote + "\"}");
        }

        JsonNode data = pageData();
        assertEquals(QuoteService.MAX_QUOTES, data.get("quotes").size());
        assertEquals("1", data.get("quotes").get(0).get("author").asText());
        assertTrue(data.get("quoteOfTheDay").asText().endsWith(quote));
    }

    @Test
    void answersManyRequestsAtOnce() throws Exception {
        save("{\"author\": \"a\", \"quote\": \"b\"}");
        try (ExecutorService clients = Executors.newFixedThreadPool(100)) {
            List<Future<String>> results = new ArrayList<>();
            for (int i = 0; i < 300; i++) {
                results.add(clients.submit(() -> pageData().get("quoteOfTheDay").asText()));
            }
            for (Future<String> result : results) {
                assertEquals("a: b", result.get());
            }
        }
    }

    @Test
    void answersMalformedRequestsWithTheRightStatus() throws IOException {
        assertEquals(400, sendRaw("nonsense\r\n\r\n").status());
        assertEquals(400, sendRaw("\r\n\r\n").status());
        assertEquals(400, sendRaw("GET quotes HTTP/1.1\r\n\r\n").status());
        assertEquals(400, sendRaw("GET /quotes FTP/1.1\r\n\r\n").status());
        assertEquals(400, sendRaw("GET /quotes HTTP/1.1\r\nno colon\r\n\r\n").status());
        assertEquals(400, sendRaw("GET /quotes HTTP/1.1\r\nContent-Length: -1\r\n\r\n").status());
        assertEquals(400, sendRaw("GET /quotes HTTP/1.1\r\nContent-Length: 1\r\nContent-Length: 2\r\n\r\nab").status());
        assertEquals(400, sendRaw("GET /quotes HTTP/1.1\r\n" + "X-Header: 1\r\n".repeat(101) + "\r\n").status());
        assertEquals(400, sendRaw("GET /" + "a".repeat(200_000) + " HTTP/1.1\r\n\r\n").status());
        assertEquals(413, sendRaw("POST /save-quote HTTP/1.1\r\nContent-Length: 2000000\r\n\r\n"
                + "x".repeat(2_000_000)).status());
        assertEquals(501, sendRaw("POST /save-quote HTTP/1.1\r\nTransfer-Encoding: chunked\r\n\r\n0\r\n\r\n").status());
        assertEquals(200, get("/quotes").status());
    }

    @Test
    void answersUnknownPathsAndMethods() throws IOException {
        assertEquals(404, get("/../pom.xml").status());
        HttpResponse response = sendRaw("DELETE /quotes HTTP/1.1\r\n\r\n");
        assertEquals(405, response.status());
        assertEquals("GET", response.header("Allow"));
    }

    @Test
    void worksWithoutTheOtherServiceAndAfterRestart() throws IOException {
        save("{\"author\": \"a\", \"quote\": \"b\"}");
        quoteOfTheDay.stop();
        assertEquals("No quote found", pageData().get("quoteOfTheDay").asText());

        quoteOfTheDay.start();
        quotes.stop();
        assertEquals(502, HttpClient.send(quoteOfTheDayPort, new HttpRequest("GET", "/quote-of-the-day")).status());

        quotes.start();
        assertEquals("a: b", pageData().get("quoteOfTheDay").asText());
    }

    private HttpResponse get(String path) throws IOException {
        return HttpClient.send(quotesPort, new HttpRequest("GET", path));
    }

    private JsonNode pageData() throws IOException {
        return mapper.readTree(get("/quotesData").body());
    }

    private HttpResponse save(String json) throws IOException {
        HttpRequest request = new HttpRequest("POST", "/save-quote");
        request.setHeader("Content-Type", "application/json; charset=UTF-8");
        request.setBody(json);
        return HttpClient.send(quotesPort, request);
    }

    private HttpResponse sendRaw(String request) throws IOException {
        try (Socket socket = new Socket(InetAddress.getLoopbackAddress(), quotesPort)) {
            socket.setSoTimeout(10_000);
            socket.getOutputStream().write(request.getBytes(StandardCharsets.UTF_8));
            return HttpResponse.read(new BufferedInputStream(socket.getInputStream()));
        }
    }
}

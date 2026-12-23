package coursework.quotes;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;

/** Main service: serves the page and stores the newest quotes in memory. */
class QuoteService implements HttpHandler {
    static final int MAX_QUOTES = 1_000;
    private static final String NO_QUOTE = "No quote found";

    private final ObjectMapper mapper = new ObjectMapper();
    private final Deque<Quote> quotes = new ArrayDeque<>();
    private final Router router = new Router()
            .add("GET", "/quotes", request -> page())
            .add("GET", "/quotesData", request -> pageData())
            .add("GET", "/quotesInternal", request -> allQuotes())
            .add("POST", "/save-quote", this::saveQuote);
    private final int quoteOfTheDayPort;
    private final String page;

    QuoteService(int quoteOfTheDayPort) throws IOException {
        this.quoteOfTheDayPort = quoteOfTheDayPort;
        try (InputStream in = QuoteService.class.getResourceAsStream("/quotes.html")) {
            page = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    @Override
    public HttpResponse handle(HttpRequest request) throws IOException {
        return router.handle(request);
    }

    private HttpResponse page() {
        return HttpResponse.html(page);
    }

    private HttpResponse pageData() throws IOException {
        return HttpResponse.json(mapper.writeValueAsString(new QuotesPageData(quoteOfTheDay(), savedQuotes())));
    }

    /** Used by the quote-of-the-day service. */
    private HttpResponse allQuotes() throws IOException {
        return HttpResponse.json(mapper.writeValueAsString(savedQuotes()));
    }

    private HttpResponse saveQuote(HttpRequest request) {
        String contentType = request.header("Content-Type");
        // A page on another website cannot send this type without permission, so it cannot save quotes here.
        if (contentType == null || !contentType.split(";", 2)[0].strip().equalsIgnoreCase("application/json")) {
            return HttpResponse.error(415, "Send the quote as application/json");
        }
        try {
            Quote quote = mapper.readValue(request.body(), Quote.class);
            if (quote == null || !quote.isValid()) {
                return HttpResponse.error(400, "Enter an author of at most " + Quote.MAX_AUTHOR_LENGTH
                        + " characters and a quote of at most " + Quote.MAX_QUOTE_LENGTH);
            }
            add(quote);
            return HttpResponse.seeOther("/quotes");
        } catch (JsonProcessingException e) {
            return HttpResponse.error(400, "The body is not a valid quote");
        }
    }

    private void add(Quote quote) {
        synchronized (quotes) {
            if (quotes.size() == MAX_QUOTES) {
                quotes.removeFirst();
            }
            quotes.addLast(quote);
        }
    }

    private List<Quote> savedQuotes() {
        synchronized (quotes) {
            return List.copyOf(quotes);
        }
    }

    private String quoteOfTheDay() {
        try {
            HttpResponse response = HttpClient.send(quoteOfTheDayPort, new HttpRequest("GET", "/quote-of-the-day"));
            if (response.status() != 200) {
                return NO_QUOTE;
            }
            Quote quote = mapper.readValue(response.body(), Quote.class);
            return quote.author() + ": " + quote.quote();
        } catch (IOException e) {
            System.err.println("Quote of the day is unavailable: " + e.getMessage());
            return NO_QUOTE;
        }
    }
}

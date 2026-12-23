package coursework.quotes;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/** Main service: serves the page and stores quotes in memory. */
class QuoteService implements HttpHandler {
    private static final String NO_QUOTE = "No quote found";

    private final ObjectMapper mapper = new ObjectMapper();
    private final List<Quote> quotes = new CopyOnWriteArrayList<>();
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
        return switch (request.route()) {
            case "GET /quotes" -> HttpResponse.html(page);
            case "GET /quotesData" -> HttpResponse.json(
                    mapper.writeValueAsString(new QuotesPageData(quoteOfTheDay(), quotes)));
            // Used by the quote-of-the-day service.
            case "GET /quotesInternal" -> HttpResponse.json(mapper.writeValueAsString(quotes));
            case "POST /save-quote" -> saveQuote(request.body());
            default -> HttpResponse.status(404);
        };
    }

    private HttpResponse saveQuote(String json) {
        try {
            Quote quote = mapper.readValue(json, Quote.class);
            if (quote == null || !quote.isComplete()) {
                return HttpResponse.status(400);
            }
            quotes.add(quote);
            return HttpResponse.seeOther("/quotes");
        } catch (JsonProcessingException e) {
            return HttpResponse.status(400);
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

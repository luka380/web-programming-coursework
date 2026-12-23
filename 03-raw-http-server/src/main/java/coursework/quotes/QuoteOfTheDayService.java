package coursework.quotes;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.util.Random;

/** Helper service: picks a random saved quote and keeps it for a fixed number of requests. */
class QuoteOfTheDayService implements HttpHandler {
    static final int REQUESTS_PER_QUOTE = 5;

    private final ObjectMapper mapper = new ObjectMapper();
    private final Random random = new Random();
    private final int quoteServicePort;
    private Quote currentQuote;
    private int requestsLeft;

    QuoteOfTheDayService(int quoteServicePort) {
        this.quoteServicePort = quoteServicePort;
    }

    @Override
    public HttpResponse handle(HttpRequest request) throws IOException {
        if (!request.route().equals("GET /quote-of-the-day")) {
            return HttpResponse.status(404);
        }
        Quote quote = nextQuote();
        return quote == null ? HttpResponse.status(404) : HttpResponse.json(mapper.writeValueAsString(quote));
    }

    private synchronized Quote nextQuote() throws IOException {
        if (requestsLeft == 0) {
            Quote[] quotes = fetchQuotes();
            if (quotes.length == 0) {
                return null;
            }
            currentQuote = quotes[random.nextInt(quotes.length)];
            requestsLeft = REQUESTS_PER_QUOTE;
        }
        requestsLeft--;
        return currentQuote;
    }

    private Quote[] fetchQuotes() throws IOException {
        HttpResponse response = HttpClient.send(quoteServicePort, new HttpRequest("GET", "/quotesInternal"));
        return mapper.readValue(response.body(), Quote[].class);
    }
}

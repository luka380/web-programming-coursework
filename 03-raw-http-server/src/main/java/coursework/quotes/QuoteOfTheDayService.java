package coursework.quotes;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.util.Random;
import java.util.concurrent.locks.ReentrantLock;

/** Helper service: picks a random saved quote and keeps it for a fixed number of requests. */
class QuoteOfTheDayService implements HttpHandler {
    static final int REQUESTS_PER_QUOTE = 5;

    private final ObjectMapper mapper = new ObjectMapper();
    private final Random random = new Random();
    private final Router router = new Router().add("GET", "/quote-of-the-day", request -> quoteOfTheDay());
    // Not "synchronized": in Java 21 that would keep a platform thread busy while waiting for the other service.
    private final ReentrantLock lock = new ReentrantLock();
    private final int quoteServicePort;
    private Quote currentQuote;
    private int requestsLeft;

    QuoteOfTheDayService(int quoteServicePort) {
        this.quoteServicePort = quoteServicePort;
    }

    @Override
    public HttpResponse handle(HttpRequest request) throws IOException {
        return router.handle(request);
    }

    private HttpResponse quoteOfTheDay() {
        try {
            Quote quote = nextQuote();
            return quote == null
                    ? HttpResponse.error(404, "There are no quotes yet")
                    : HttpResponse.json(mapper.writeValueAsString(quote));
        } catch (IOException e) {
            System.err.println("The quote service is unavailable: " + e.getMessage());
            return HttpResponse.error(502, "The quote service is unavailable");
        }
    }

    private Quote nextQuote() throws IOException {
        lock.lock();
        try {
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
        } finally {
            lock.unlock();
        }
    }

    private Quote[] fetchQuotes() throws IOException {
        HttpResponse response = HttpClient.send(quoteServicePort, new HttpRequest("GET", "/quotesInternal"));
        return mapper.readValue(response.body(), Quote[].class);
    }
}

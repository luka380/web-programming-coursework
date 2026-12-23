package coursework.quotes;

import java.io.IOException;

/** Turns one HTTP request into one response. */
@FunctionalInterface
interface HttpHandler {
    HttpResponse handle(HttpRequest request) throws IOException;
}

package coursework.quotes;

import java.io.IOException;
import java.io.InputStream;
import java.util.Map;

class HttpResponse extends HttpMessage {
    /** Responses are only read from the other service, which can return every saved quote at once. */
    private static final int MAX_BODY_BYTES = 8 * 1024 * 1024;
    private static final Map<Integer, String> REASONS = Map.ofEntries(
            Map.entry(200, "OK"),
            Map.entry(303, "See Other"),
            Map.entry(400, "Bad Request"),
            Map.entry(404, "Not Found"),
            Map.entry(405, "Method Not Allowed"),
            Map.entry(408, "Request Timeout"),
            Map.entry(413, "Content Too Large"),
            Map.entry(415, "Unsupported Media Type"),
            Map.entry(500, "Internal Server Error"),
            Map.entry(501, "Not Implemented"),
            Map.entry(502, "Bad Gateway"));

    private final int status;

    private HttpResponse(int status) {
        this.status = status;
    }

    static HttpResponse error(int status, String message) {
        return withBody(status, "text/plain; charset=UTF-8", message);
    }

    static HttpResponse json(String body) {
        return withBody(200, "application/json", body);
    }

    static HttpResponse html(String body) {
        return withBody(200, "text/html; charset=UTF-8", body);
    }

    static HttpResponse seeOther(String location) {
        HttpResponse response = new HttpResponse(303);
        response.setHeader("Location", location);
        return response;
    }

    private static HttpResponse withBody(int status, String contentType, String body) {
        HttpResponse response = new HttpResponse(status);
        response.setHeader("Content-Type", contentType);
        response.setBody(body);
        return response;
    }

    static HttpResponse read(InputStream in) throws IOException {
        String[] statusLine = readLine(in).split(" ", 3);
        HttpResponse response;
        try {
            response = new HttpResponse(Integer.parseInt(statusLine[1]));
        } catch (ArrayIndexOutOfBoundsException | NumberFormatException e) {
            throw new MalformedMessageException("Invalid status line");
        }
        response.readHeadersAndBody(in, MAX_BODY_BYTES);
        return response;
    }

    int status() {
        return status;
    }

    @Override
    String startLine() {
        return HTTP_VERSION + " " + status + " " + REASONS.getOrDefault(status, "Unknown");
    }
}

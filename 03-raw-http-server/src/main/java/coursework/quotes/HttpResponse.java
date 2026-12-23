package coursework.quotes;

import java.io.IOException;
import java.io.InputStream;
import java.util.Map;

class HttpResponse extends HttpMessage {
    private static final Map<Integer, String> REASONS = Map.of(
            200, "OK",
            303, "See Other",
            400, "Bad Request",
            404, "Not Found",
            500, "Internal Server Error");

    private final int status;

    private HttpResponse(int status) {
        this.status = status;
    }

    static HttpResponse status(int status) {
        return new HttpResponse(status);
    }

    static HttpResponse json(String body) {
        return ok("application/json", body);
    }

    static HttpResponse html(String body) {
        return ok("text/html; charset=UTF-8", body);
    }

    static HttpResponse seeOther(String location) {
        HttpResponse response = new HttpResponse(303);
        response.setHeader("Location", location);
        return response;
    }

    private static HttpResponse ok(String contentType, String body) {
        HttpResponse response = new HttpResponse(200);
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
        response.readHeadersAndBody(in);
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

package coursework.quotes;

import java.io.IOException;
import java.io.InputStream;

class HttpRequest extends HttpMessage {
    private static final int MAX_BODY_BYTES = 64 * 1024;

    private final String method;
    private final String path;

    HttpRequest(String method, String path) {
        this.method = method;
        this.path = path;
    }

    static HttpRequest read(InputStream in) throws IOException {
        String[] requestLine = readLine(in).split(" ");
        if (requestLine.length != 3 || !requestLine[1].startsWith("/") || !requestLine[2].startsWith("HTTP/1.")) {
            throw new MalformedMessageException("Invalid request line");
        }
        HttpRequest request = new HttpRequest(requestLine[0], requestLine[1]);
        request.readHeadersAndBody(in, MAX_BODY_BYTES);
        return request;
    }

    String method() {
        return method;
    }

    /** The requested path without the query string. No page in this project uses a query string. */
    String path() {
        return path.split("\\?", 2)[0];
    }

    @Override
    String startLine() {
        return method + " " + path + " " + HTTP_VERSION;
    }
}

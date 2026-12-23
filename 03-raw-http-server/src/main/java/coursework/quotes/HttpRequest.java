package coursework.quotes;

import java.io.IOException;
import java.io.InputStream;

class HttpRequest extends HttpMessage {
    private final String method;
    private final String path;

    HttpRequest(String method, String path) {
        this.method = method;
        this.path = path;
    }

    static HttpRequest read(InputStream in) throws IOException {
        String[] requestLine = readLine(in).split(" ");
        if (requestLine.length != 3) {
            throw new MalformedMessageException("Invalid request line");
        }
        HttpRequest request = new HttpRequest(requestLine[0], requestLine[1]);
        request.readHeadersAndBody(in);
        return request;
    }

    /** Method and path together, for example "GET /quotes". */
    String route() {
        return method + " " + path;
    }

    @Override
    String startLine() {
        return route() + " " + HTTP_VERSION;
    }
}

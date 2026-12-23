package coursework.quotes;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.TreeMap;

/** The parts shared by HTTP requests and responses: headers, body and the wire format. */
abstract class HttpMessage {
    static final String HTTP_VERSION = "HTTP/1.0";
    private static final int MAX_LINE_BYTES = 8 * 1024;
    private static final int MAX_BODY_BYTES = 1024 * 1024;

    // Header names are case-insensitive in HTTP.
    private final Map<String, String> headers = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
    private String body = "";

    abstract String startLine();

    String header(String name) {
        return headers.get(name);
    }

    void setHeader(String name, String value) {
        headers.put(name, value);
    }

    String body() {
        return body;
    }

    void setBody(String body) {
        this.body = body;
    }

    /** Serializes the message. Content-Length is the size of the encoded body, not its character count. */
    byte[] toBytes() {
        byte[] bodyBytes = body.getBytes(StandardCharsets.UTF_8);
        setHeader("Content-Length", String.valueOf(bodyBytes.length));

        StringBuilder head = new StringBuilder(startLine()).append("\r\n");
        headers.forEach((name, value) -> head.append(name).append(": ").append(value).append("\r\n"));
        head.append("\r\n");

        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        bytes.writeBytes(head.toString().getBytes(StandardCharsets.UTF_8));
        bytes.writeBytes(bodyBytes);
        return bytes.toByteArray();
    }

    /** Reads headers and body from a stream whose start line has already been consumed. */
    void readHeadersAndBody(InputStream in) throws IOException {
        String line;
        while (!(line = readLine(in)).isEmpty()) {
            String[] parts = line.split(":", 2);
            if (parts.length == 2) {
                setHeader(parts[0].strip(), parts[1].strip());
            }
        }
        setBody(new String(readBody(in), StandardCharsets.UTF_8));
    }

    private byte[] readBody(InputStream in) throws IOException {
        int length;
        try {
            length = Integer.parseInt(headers.getOrDefault("Content-Length", "0"));
        } catch (NumberFormatException e) {
            throw new MalformedMessageException("Invalid Content-Length");
        }
        if (length < 0 || length > MAX_BODY_BYTES) {
            throw new MalformedMessageException("Unsupported Content-Length");
        }
        byte[] bytes = in.readNBytes(length);
        if (bytes.length < length) {
            throw new MalformedMessageException("Body is shorter than Content-Length");
        }
        return bytes;
    }

    /** Reads one line as bytes, so that nothing after it is buffered and lost. */
    static String readLine(InputStream in) throws IOException {
        ByteArrayOutputStream line = new ByteArrayOutputStream();
        int next;
        while ((next = in.read()) != '\n') {
            if (next == -1) {
                throw new MalformedMessageException("Connection closed before the message was complete");
            }
            if (line.size() == MAX_LINE_BYTES) {
                throw new MalformedMessageException("Line is too long");
            }
            line.write(next);
        }
        return line.toString(StandardCharsets.UTF_8).stripTrailing();
    }

    static class MalformedMessageException extends IOException {
        MalformedMessageException(String message) {
            super(message);
        }
    }
}

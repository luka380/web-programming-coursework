package coursework.quotes;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class HttpMessageTest {
    @Test
    void contentLengthCountsBytes() throws IOException {
        HttpResponse sent = HttpResponse.json("\"čaša\"");

        HttpResponse received = HttpResponse.read(new ByteArrayInputStream(sent.toBytes()));

        assertEquals("8", received.header("Content-Length"));
        assertEquals("\"čaša\"", received.body());
    }

    @Test
    void readsMultilineBodyAndIgnoresHeaderCase() throws IOException {
        HttpRequest request = parse("POST /save-quote HTTP/1.1\r\ncontent-length: 6\r\n\r\na\r\nb\r\n");

        assertEquals("POST", request.method());
        assertEquals("/save-quote", request.path());
        assertEquals("a\r\nb\r\n", request.body());
    }

    @Test
    void rejectsMalformedRequests() {
        assertThrows(MalformedMessageException.class, () -> parse("nonsense\r\n\r\n"));
        assertThrows(MalformedMessageException.class,
                () -> parse("POST / HTTP/1.0\r\nContent-Length: many\r\n\r\n"));
        assertThrows(MalformedMessageException.class,
                () -> parse("POST / HTTP/1.0\r\nContent-Length: 10\r\n\r\nshort"));
    }

    private static HttpRequest parse(String raw) throws IOException {
        return HttpRequest.read(new ByteArrayInputStream(raw.getBytes(StandardCharsets.UTF_8)));
    }
}

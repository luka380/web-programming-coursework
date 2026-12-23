package coursework.quotes;

import java.io.BufferedInputStream;
import java.io.IOException;
import java.net.InetAddress;
import java.net.Socket;

/** Sends a single request to another service on this machine. */
final class HttpClient {
    private static final int READ_TIMEOUT_MILLIS = 2_000;

    private HttpClient() {
    }

    static HttpResponse send(int port, HttpRequest request) throws IOException {
        try (Socket socket = new Socket(InetAddress.getLoopbackAddress(), port)) {
            socket.setSoTimeout(READ_TIMEOUT_MILLIS);
            socket.getOutputStream().write(request.toBytes());
            return HttpResponse.read(new BufferedInputStream(socket.getInputStream()));
        }
    }
}

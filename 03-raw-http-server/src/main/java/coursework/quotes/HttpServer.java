package coursework.quotes;

import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.time.Duration;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Minimal HTTP server on top of ServerSocket. Handles one request per connection, only from this computer. */
class HttpServer {
    private static final int READ_TIMEOUT_MILLIS = 5_000;
    private static final Duration DRAIN_TIME = Duration.ofSeconds(2);

    private final int port;
    private final HttpHandler handler;
    private ServerSocket serverSocket;
    private ExecutorService threadPool;

    HttpServer(int port, HttpHandler handler) {
        this.port = port;
        this.handler = handler;
    }

    void start() throws IOException {
        if (isRunning()) {
            System.out.println("Server on port " + port + " is already running");
            return;
        }
        ServerSocket socket;
        try {
            socket = new ServerSocket(port, 0, InetAddress.getLoopbackAddress());
        } catch (IOException e) {
            throw new IOException("Could not start on port " + port + ": " + e.getMessage(), e);
        }
        // The two services wait for each other. With a fixed number of threads, enough requests at once could occupy
        // all of them and leave none for the request that would let them continue.
        ExecutorService pool = Executors.newVirtualThreadPerTaskExecutor();
        serverSocket = socket;
        threadPool = pool;
        new Thread(() -> acceptConnections(socket, pool), "accept-" + port).start();
        System.out.println("Server started on port " + port);
    }

    void stop() throws IOException {
        if (!isRunning()) {
            System.out.println("Server on port " + port + " is already stopped");
            return;
        }
        serverSocket.close();
        threadPool.shutdown();
        System.out.println("Server on port " + port + " stopped");
    }

    boolean isRunning() {
        return serverSocket != null && !serverSocket.isClosed();
    }

    private void acceptConnections(ServerSocket serverSocket, ExecutorService threadPool) {
        while (!serverSocket.isClosed()) {
            try {
                Socket connection = serverSocket.accept();
                threadPool.execute(() -> serve(connection));
            } catch (IOException e) {
                // stop() closes the socket, which ends a pending accept() with an exception.
                if (!serverSocket.isClosed()) {
                    System.err.println("Could not accept a connection: " + e.getMessage());
                }
            }
        }
    }

    private void serve(Socket connection) {
        try (connection) {
            connection.setSoTimeout(READ_TIMEOUT_MILLIS);
            InputStream in = new BufferedInputStream(connection.getInputStream());
            HttpResponse response = respond(in);
            response.setHeader("Connection", "close");
            connection.getOutputStream().write(response.toBytes());
            connection.shutdownOutput();
            drain(in);
        } catch (IOException e) {
            System.err.println("Connection error: " + e.getMessage());
        }
    }

    private HttpResponse respond(InputStream in) throws IOException {
        HttpRequest request;
        try {
            request = HttpRequest.read(in);
        } catch (MalformedMessageException e) {
            return HttpResponse.error(e.status(), e.getMessage());
        } catch (SocketTimeoutException e) {
            return HttpResponse.error(408, "The request did not arrive in time");
        }
        try {
            return handler.handle(request);
        } catch (IOException | RuntimeException e) {
            e.printStackTrace();
            return HttpResponse.error(500, "Internal server error");
        }
    }

    /**
     * Reads what is left of a refused request. Closing a connection with unread data resets it, and the client
     * could lose the response.
     */
    private static void drain(InputStream in) throws IOException {
        byte[] buffer = new byte[8 * 1024];
        long deadline = System.nanoTime() + DRAIN_TIME.toNanos();
        while (in.read(buffer) != -1 && System.nanoTime() < deadline) {
            // The data is not needed.
        }
    }
}

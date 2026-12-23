package coursework.quotes;

import java.io.BufferedInputStream;
import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Minimal HTTP server on top of ServerSocket. Handles one request per connection. */
class HttpServer {
    private static final int THREAD_COUNT = 20;
    private static final int READ_TIMEOUT_MILLIS = 5_000;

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
        ServerSocket socket = new ServerSocket(port);
        ExecutorService pool = Executors.newFixedThreadPool(THREAD_COUNT);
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
            HttpResponse response = respond(connection);
            connection.getOutputStream().write(response.toBytes());
        } catch (IOException e) {
            System.err.println("Connection error: " + e.getMessage());
        }
    }

    private HttpResponse respond(Socket connection) throws IOException {
        try {
            return handler.handle(HttpRequest.read(new BufferedInputStream(connection.getInputStream())));
        } catch (HttpMessage.MalformedMessageException e) {
            return HttpResponse.status(400);
        } catch (RuntimeException e) {
            e.printStackTrace();
            return HttpResponse.status(500);
        }
    }
}

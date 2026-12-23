package coursework.chat;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Accepts connections and shares messages between all connected clients.
 *
 * <p>Joining, leaving and publishing hold the same lock, so all users see events in the same order.
 * None of them waits for the network: {@link ClientHandler#send} only puts the message in a queue.
 */
public class ChatServer implements AutoCloseable {
    static final int MAX_CLIENTS = 10;
    private static final int MAX_WAITING = 50;
    private static final int HISTORY_SIZE = 100;
    private static final List<String> BLOCKED_WORDS = List.of("ime", "sta");

    private final Map<String, ClientHandler> clients = new HashMap<>();
    private final MessageHistory history = new MessageHistory(HISTORY_SIZE);
    private final WordFilter wordFilter = new WordFilter(BLOCKED_WORDS);
    private final AtomicInteger connections = new AtomicInteger();
    private final ExecutorService threadPool = Executors.newFixedThreadPool(MAX_CLIENTS);
    private final ServerSocket serverSocket;

    ChatServer(int port) throws IOException {
        serverSocket = new ServerSocket(port);
    }

    public static void main(String[] args) {
        try (ChatServer server = new ChatServer(ChatProtocol.PORT)) {
            System.out.println("Chat server is listening on port " + server.port());
            server.run();
        } catch (IOException e) {
            System.err.println("Could not start the server on port " + ChatProtocol.PORT + ": " + e.getMessage());
            System.exit(1);
        }
    }

    int port() {
        return serverSocket.getLocalPort();
    }

    /** Accepts clients until the server is closed. */
    void run() {
        while (!serverSocket.isClosed()) {
            try {
                accept(serverSocket.accept());
            } catch (IOException e) {
                // close() ends a pending accept() with an exception.
                if (!serverSocket.isClosed()) {
                    System.err.println("Could not accept a connection: " + e.getMessage());
                }
            }
        }
    }

    private void accept(Socket socket) throws IOException {
        ClientHandler client = new ClientHandler(socket, this);
        int count = connections.incrementAndGet();
        if (count > MAX_CLIENTS + MAX_WAITING) {
            connections.decrementAndGet();
            client.send(ChatProtocol.TRY_LATER);
            client.close();
            return;
        }
        if (count > MAX_CLIENTS) {
            client.send(ChatProtocol.CHAT_FULL);
        }
        threadPool.execute(() -> {
            try {
                client.run();
            } finally {
                connections.decrementAndGet();
            }
        });
    }

    /** Adds the client and sends it the message history, unless the username is already in use. */
    synchronized boolean join(String username, ClientHandler client) {
        if (clients.putIfAbsent(key(username), client) != null) {
            return false;
        }
        client.send(ChatProtocol.WELCOME_PREFIX + username + "!");
        history.snapshot().forEach(client::send);
        broadcast(username + " has joined the chat.");
        return true;
    }

    synchronized void leave(String username) {
        clients.remove(key(username));
        broadcast(username + " has left the chat.");
    }

    /** Masks blocked words, remembers the message and sends it to everyone. */
    synchronized void publish(String sender, String text) {
        String message = sender + ": " + wordFilter.mask(text);
        history.add(message);
        broadcast(message);
    }

    private void broadcast(String message) {
        clients.values().forEach(client -> client.send(message));
    }

    /** Names that differ only in letter case are too easy to confuse, so they count as the same name. */
    private static String key(String username) {
        return username.toLowerCase(Locale.ROOT);
    }

    @Override
    public void close() throws IOException {
        serverSocket.close();
        threadPool.shutdown();
    }
}

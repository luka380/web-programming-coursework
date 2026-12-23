package coursework.chat;

import java.io.IOException;
import java.net.ServerSocket;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Accepts connections and shares messages between all connected clients. */
public class ChatServer {
    private static final int MAX_CLIENTS = 10;
    private static final int HISTORY_SIZE = 100;
    private static final List<String> BLOCKED_WORDS = List.of("ime", "sta");

    private final Map<String, ClientHandler> clients = new ConcurrentHashMap<>();
    private final MessageHistory history = new MessageHistory(HISTORY_SIZE);
    private final WordFilter wordFilter = new WordFilter(BLOCKED_WORDS);

    public static void main(String[] args) throws IOException {
        new ChatServer().run();
    }

    private void run() throws IOException {
        try (ServerSocket serverSocket = new ServerSocket(ChatProtocol.PORT);
             ExecutorService threadPool = Executors.newFixedThreadPool(MAX_CLIENTS)) {
            System.out.println("Chat server is listening on port " + ChatProtocol.PORT);
            while (true) {
                threadPool.execute(new ClientHandler(serverSocket.accept(), this));
            }
        }
    }

    /** Registers the client unless the username is already in use. */
    boolean join(String username, ClientHandler client) {
        return clients.putIfAbsent(username, client) == null;
    }

    void leave(String username) {
        clients.remove(username);
    }

    void broadcast(String message) {
        clients.values().forEach(client -> client.send(message));
    }

    List<String> messageHistory() {
        return history.snapshot();
    }

    void addToHistory(String message) {
        history.add(message);
    }

    String censor(String message) {
        return wordFilter.mask(message);
    }
}

package coursework.chat;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/** Serves one connected client on its own thread. */
class ClientHandler implements Runnable {
    private static final DateTimeFormatter TIMESTAMP = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final Socket socket;
    private final ChatServer server;
    private PrintWriter out;

    ClientHandler(Socket socket, ChatServer server) {
        this.socket = socket;
        this.server = server;
    }

    void send(String message) {
        out.println(message);
    }

    @Override
    public void run() {
        try (socket;
             BufferedReader in = new BufferedReader(
                     new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
             PrintWriter writer = new PrintWriter(socket.getOutputStream(), true, StandardCharsets.UTF_8)) {
            out = writer;
            String username = register(in);
            if (username != null) {
                chat(username, in);
            }
        } catch (IOException e) {
            System.err.println("Connection error: " + e.getMessage());
        }
    }

    /** Asks for a username until a free one is given. Returns null if the client disconnects first. */
    private String register(BufferedReader in) throws IOException {
        send(ChatProtocol.USERNAME_PROMPT);
        String username;
        while ((username = in.readLine()) != null) {
            username = username.strip();
            if (!username.isEmpty() && server.join(username, this)) {
                return username;
            }
            send(ChatProtocol.USERNAME_REJECTED);
        }
        return null;
    }

    private void chat(String username, BufferedReader in) throws IOException {
        try {
            send(ChatProtocol.WELCOME_PREFIX + username + "!");
            server.messageHistory().forEach(this::send);
            server.broadcast(username + " has joined the chat.");

            String text;
            while ((text = in.readLine()) != null && !text.equalsIgnoreCase(ChatProtocol.EXIT_COMMAND)) {
                String message = LocalDateTime.now().format(TIMESTAMP) + " - " + username + ": " + server.censor(text);
                server.addToHistory(message);
                server.broadcast(message);
            }
        } finally {
            server.leave(username);
            server.broadcast(username + " has left the chat.");
        }
    }
}

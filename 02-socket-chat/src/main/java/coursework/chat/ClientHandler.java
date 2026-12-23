package coursework.chat;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.regex.Pattern;

/**
 * Serves one connected client. The handler's own thread reads from the client, and a second thread writes to it,
 * so a client that stops reading never makes the rest of the chat wait.
 */
class ClientHandler implements Runnable {
    private static final DateTimeFormatter TIMESTAMP = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final Pattern USERNAME =
            Pattern.compile("[\\p{L}\\p{M}\\p{N}._-]{1," + ChatProtocol.MAX_USERNAME_LENGTH + "}");
    /** Control characters and text direction marks could change how other users' terminals show the chat. */
    private static final Pattern UNSAFE_CHARACTERS = Pattern.compile("[\\p{Cc}\\u202A-\\u202E\\u2066-\\u2069]");
    private static final int REGISTRATION_TIMEOUT_MILLIS = 60_000;
    /** A client that is this many messages behind is disconnected. */
    private static final int OUTBOX_SIZE = 1_000;
    private static final Duration FLUSH_TIMEOUT = Duration.ofSeconds(2);
    /** Compared by identity, so no real message can be mistaken for it. */
    private static final String END = new String("end");

    private final Socket socket;
    private final ChatServer server;
    private final BlockingQueue<String> outbox = new ArrayBlockingQueue<>(OUTBOX_SIZE);
    private final Thread writer;

    ClientHandler(Socket socket, ChatServer server) {
        this.socket = socket;
        this.server = server;
        writer = Thread.ofVirtual().start(this::writeMessages);
    }

    /** Queues a message and returns at once. */
    void send(String message) {
        if (!outbox.offer(message)) {
            disconnect();
        }
    }

    @Override
    public void run() {
        try {
            socket.setKeepAlive(true);
            // Sends short messages at once. By default, the system can hold them back to fill a larger packet.
            socket.setTcpNoDelay(true);
            LineReader in = new LineReader(
                    new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8)),
                    ChatProtocol.MAX_MESSAGE_LENGTH);
            String username = register(in);
            if (username != null) {
                chat(username, in);
            }
        } catch (IOException e) {
            System.err.println("Connection error: " + e.getMessage());
        } finally {
            close();
        }
    }

    /** Asks for a username until a free one is given. Returns null if the client leaves or waits too long. */
    private String register(LineReader in) throws IOException {
        socket.setSoTimeout(REGISTRATION_TIMEOUT_MILLIS);
        send(ChatProtocol.USERNAME_PROMPT);
        try {
            String username;
            while ((username = in.readLine()) != null && !isExit(username)) {
                // The same letter can be encoded in several ways, which would allow names that look identical.
                username = Normalizer.normalize(username.strip(), Normalizer.Form.NFC);
                if (!USERNAME.matcher(username).matches()) {
                    send(ChatProtocol.USERNAME_INVALID);
                } else if (server.join(username, this)) {
                    return username;
                } else {
                    send(ChatProtocol.USERNAME_TAKEN);
                }
            }
        } catch (SocketTimeoutException e) {
            send(ChatProtocol.REGISTRATION_TIMEOUT);
        }
        return null;
    }

    private void chat(String username, LineReader in) throws IOException {
        try {
            socket.setSoTimeout(0);
            String text;
            while ((text = in.readLine()) != null && !isExit(text)) {
                if (text.length() > ChatProtocol.MAX_MESSAGE_LENGTH) {
                    send(ChatProtocol.MESSAGE_TOO_LONG);
                } else if (!text.isBlank()) {
                    server.publish(LocalDateTime.now().format(TIMESTAMP) + " - " + username,
                            UNSAFE_CHARACTERS.matcher(text).replaceAll(" "));
                }
            }
        } finally {
            server.leave(username);
        }
    }

    private static boolean isExit(String text) {
        return text.strip().equalsIgnoreCase(ChatProtocol.EXIT_COMMAND);
    }

    private void writeMessages() {
        try (Writer out = new BufferedWriter(
                new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8))) {
            String message;
            while ((message = outbox.take()) != END) {
                out.write(message);
                out.write('\n');
                if (outbox.isEmpty()) {
                    out.flush();
                }
            }
        } catch (IOException | InterruptedException e) {
            // The client is gone. Closing the socket also ends the thread that reads from it.
            disconnect();
        }
    }

    /** Sends what is still queued, then closes the connection. */
    void close() {
        try {
            if (outbox.offer(END)) {
                writer.join(FLUSH_TIMEOUT);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        disconnect();
    }

    private void disconnect() {
        try {
            socket.close();
        } catch (IOException e) {
            System.err.println("Could not close a connection: " + e.getMessage());
        }
    }
}

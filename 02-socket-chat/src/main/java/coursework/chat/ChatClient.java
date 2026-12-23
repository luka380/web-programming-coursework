package coursework.chat;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintStream;
import java.io.PrintWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

/** Console client: one thread prints server messages while the main thread sends typed lines. */
public class ChatClient {
    private static final String DEFAULT_HOST = "localhost";
    private static final Duration LEAVE_TIMEOUT = Duration.ofSeconds(2);

    private final BufferedReader keyboard;
    private final PrintStream screen;
    private volatile boolean leaving;

    ChatClient(BufferedReader keyboard, PrintStream screen) {
        this.keyboard = keyboard;
        this.screen = screen;
    }

    public static void main(String[] args) {
        String host = args.length > 0 ? args[0] : DEFAULT_HOST;
        try {
            new ChatClient(new BufferedReader(new InputStreamReader(System.in)), System.out)
                    .run(host, ChatProtocol.PORT);
        } catch (IOException e) {
            System.err.println("Could not reach the chat server at " + host + ":" + ChatProtocol.PORT
                    + ". Is it running?");
            System.exit(1);
        }
    }

    void run(String host, int port) throws IOException {
        try (Socket socket = new Socket(host, port);
             BufferedReader in = new BufferedReader(
                     new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
             PrintWriter out = new PrintWriter(socket.getOutputStream(), true, StandardCharsets.UTF_8)) {
            // Sends each typed line at once.
            socket.setTcpNoDelay(true);
            if (register(in, out)) {
                Thread printer = Thread.ofPlatform().daemon().start(() -> printMessages(in));
                sendMessages(out);
                // The server closes the connection after "exit". Until then it may still send messages.
                printer.join(LEAVE_TIMEOUT);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private boolean register(BufferedReader in, PrintWriter out) throws IOException {
        String serverMessage;
        while ((serverMessage = in.readLine()) != null) {
            screen.println(serverMessage);
            if (serverMessage.startsWith(ChatProtocol.WELCOME_PREFIX)) {
                return true;
            }
            if (ChatProtocol.asksForUsername(serverMessage)) {
                String username = keyboard.readLine();
                if (username == null) {
                    return false;
                }
                out.println(username);
            }
        }
        return false;
    }

    private void sendMessages(PrintWriter out) throws IOException {
        String text;
        while ((text = keyboard.readLine()) != null && !text.strip().equalsIgnoreCase(ChatProtocol.EXIT_COMMAND)) {
            out.println(text);
        }
        leaving = true;
        out.println(ChatProtocol.EXIT_COMMAND);
    }

    private void printMessages(BufferedReader in) {
        try {
            String message;
            while ((message = in.readLine()) != null) {
                screen.println(message);
            }
        } catch (IOException e) {
            // Reported below: a broken connection means the same to the user as a closed one.
        }
        if (!leaving) {
            screen.println("Disconnected from the server.");
            // The main thread is waiting for the keyboard, which cannot be interrupted.
            System.exit(1);
        }
    }
}

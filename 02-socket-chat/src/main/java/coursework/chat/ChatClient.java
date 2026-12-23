package coursework.chat;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

/** Console client: one thread prints server messages while the main thread sends typed lines. */
public class ChatClient {
    private static final String SERVER_ADDRESS = "localhost";

    public static void main(String[] args) throws IOException {
        try (Socket socket = new Socket(SERVER_ADDRESS, ChatProtocol.PORT);
             BufferedReader in = new BufferedReader(
                     new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
             PrintWriter out = new PrintWriter(socket.getOutputStream(), true, StandardCharsets.UTF_8)) {
            BufferedReader keyboard = new BufferedReader(new InputStreamReader(System.in));

            if (register(in, out, keyboard)) {
                Thread.ofPlatform().daemon().start(() -> printMessages(in));
                sendMessages(out, keyboard);
            }
        }
    }

    private static boolean register(BufferedReader in, PrintWriter out, BufferedReader keyboard) throws IOException {
        String serverMessage;
        while ((serverMessage = in.readLine()) != null) {
            System.out.println(serverMessage);
            if (serverMessage.startsWith(ChatProtocol.WELCOME_PREFIX)) {
                return true;
            }
            String username = keyboard.readLine();
            if (username == null) {
                return false;
            }
            out.println(username);
        }
        return false;
    }

    private static void sendMessages(PrintWriter out, BufferedReader keyboard) throws IOException {
        String text;
        while ((text = keyboard.readLine()) != null && !text.equalsIgnoreCase(ChatProtocol.EXIT_COMMAND)) {
            out.println(text);
        }
        out.println(ChatProtocol.EXIT_COMMAND);
    }

    private static void printMessages(BufferedReader in) {
        try {
            String message;
            while ((message = in.readLine()) != null) {
                System.out.println(message);
            }
            System.out.println("Disconnected from the server.");
        } catch (IOException e) {
            // The socket was closed because the user left the chat.
        }
    }
}

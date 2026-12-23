package coursework.chat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.InetAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

/** Talks to a real server over TCP. */
@Timeout(30)
class ChatServerTest {
    private final List<Connection> connections = new ArrayList<>();
    private ChatServer server;

    @BeforeEach
    void startServer() throws IOException {
        server = new ChatServer(0);
        Thread.ofPlatform().daemon().start(server::run);
    }

    @AfterEach
    void stopServer() throws IOException {
        for (Connection connection : connections) {
            connection.socket.close();
        }
        server.close();
    }

    @Test
    void messagesReachEveryone() throws IOException {
        Connection ana = join("ana");
        Connection bob = join("bob");
        assertEquals("bob has joined the chat.", ana.readLine());

        bob.send("Zdravo, STA radiš?");

        assertTrue(ana.readLine().endsWith(" - bob: Zdravo, s** radiš?"));
        assertTrue(bob.readLine().endsWith(" - bob: Zdravo, s** radiš?"));
        bob.send("exit");
        assertEquals("bob has left the chat.", ana.readLine());
        assertNull(bob.readLine());
    }

    @Test
    void newUserReceivesHistoryAfterTheWelcome() throws IOException {
        Connection ana = join("ana");
        for (int i = 0; i < 105; i++) {
            ana.send("message " + i);
            ana.readLine();
        }

        Connection bob = connect();
        bob.readLine();
        bob.send("bob");

        assertEquals("Welcome, bob!", bob.readLine());
        for (int i = 5; i < 105; i++) {
            assertTrue(bob.readLine().endsWith("ana: message " + i));
        }
        assertEquals("bob has joined the chat.", bob.readLine());
    }

    @Test
    void asksAgainForUnusableNames() throws IOException {
        join("Ana");
        Connection other = connect();
        assertEquals(ChatProtocol.USERNAME_PROMPT, other.readLine());

        for (String name : List.of("", "   ", "two words", "\u001b[31mred", "x".repeat(21), "x".repeat(100_000))) {
            other.send(name);
            assertEquals(ChatProtocol.USERNAME_INVALID, other.readLine());
        }
        for (String name : List.of("Ana", " ana ")) {
            other.send(name);
            assertEquals(ChatProtocol.USERNAME_TAKEN, other.readLine());
        }
        other.send("Žoža_1");
        assertEquals("Welcome, Žoža_1!", other.readLine());
    }

    @Test
    void nameIsFreeAgainAfterDisconnecting() throws IOException {
        Connection ana = join("ana");
        Connection bob = join("bob");
        ana.readLine();
        // A zero linger time makes close() reset the connection, as when a program crashes.
        bob.socket.setSoLinger(true, 0);
        bob.socket.close();
        assertEquals("bob has left the chat.", ana.readLine());

        join("bob");
    }

    @Test
    void refusesLongMessagesAndCleansControlCharacters() throws IOException {
        Connection ana = join("ana");

        ana.send("x".repeat(1_000_000));
        assertEquals(ChatProtocol.MESSAGE_TOO_LONG, ana.readLine());
        ana.send("");
        ana.send("a\u001b[2Jb");
        assertTrue(ana.readLine().endsWith(" - ana: a [2Jb"));
    }

    @Test
    void clientThatStopsReadingDoesNotBlockTheOthers() throws IOException {
        Connection stalled = join("stalled");
        Connection ana = join("ana");
        Connection bob = join("bob");
        ana.readLine();

        // Together this is far more than the stalled client's buffers can hold.
        String text = "y".repeat(ChatProtocol.MAX_MESSAGE_LENGTH);
        for (int batch = 0; batch < 300; batch++) {
            for (int i = 0; i < 100; i++) {
                ana.send(text);
            }
            assertEquals(100, ana.readMessages(100, text).size());
            assertEquals(100, bob.readMessages(100, text).size());
        }

        assertFalse(stalled.readUntil("bob has left the chat."), "The stalled client should have been disconnected");
    }

    @Test
    void eleventhClientIsToldToWait() throws IOException {
        List<Connection> users = new ArrayList<>();
        for (int i = 0; i < ChatServer.MAX_CLIENTS; i++) {
            users.add(join("user" + i));
        }

        Connection waiting = connect();
        assertEquals(ChatProtocol.CHAT_FULL, waiting.readLine());
        users.getFirst().send("exit");
        assertEquals(ChatProtocol.USERNAME_PROMPT, waiting.readLine());
    }

    @Test
    void manyClientsAtOnceSeeTheSameMessagesInTheSameOrder() throws Exception {
        int messagesEach = 50;
        List<Connection> users = new ArrayList<>();
        for (int i = 0; i < ChatServer.MAX_CLIENTS; i++) {
            users.add(join("user" + i));
        }
        List<Thread> senders = users.stream().map(user -> Thread.ofPlatform().start(() -> {
            for (int i = 0; i < messagesEach; i++) {
                user.send("text " + i);
            }
        })).toList();
        for (Thread sender : senders) {
            sender.join();
        }

        List<String> expected = users.getFirst().readMessages(users.size() * messagesEach, "text ");
        for (Connection user : users.subList(1, users.size())) {
            assertEquals(expected, user.readMessages(expected.size(), "text "));
        }
    }

    private Connection connect() throws IOException {
        Connection connection = new Connection(new Socket(InetAddress.getLoopbackAddress(), server.port()));
        connections.add(connection);
        return connection;
    }

    private Connection join(String username) throws IOException {
        Connection connection = connect();
        assertEquals(ChatProtocol.USERNAME_PROMPT, connection.readLine());
        connection.send(username);
        assertEquals("Welcome, " + username + "!", connection.readLine());
        assertTrue(connection.readUntil(username + " has joined the chat."));
        return connection;
    }

    private static class Connection {
        private final Socket socket;
        private final BufferedReader in;

        Connection(Socket socket) throws IOException {
            this.socket = socket;
            socket.setSoTimeout(10_000);
            socket.setTcpNoDelay(true);
            in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
        }

        void send(String line) {
            try {
                socket.getOutputStream().write((line + "\n").getBytes(StandardCharsets.UTF_8));
            } catch (IOException e) {
                throw new AssertionError(e);
            }
        }

        String readLine() throws IOException {
            return in.readLine();
        }

        /** Returns false if the server disconnects before a line with this ending arrives. */
        boolean readUntil(String ending) {
            try {
                String line;
                while ((line = in.readLine()) != null) {
                    if (line.endsWith(ending)) {
                        return true;
                    }
                }
            } catch (IOException e) {
                // A reset connection is also a disconnect.
            }
            return false;
        }

        List<String> readMessages(int count, String text) throws IOException {
            List<String> messages = new ArrayList<>();
            while (messages.size() < count) {
                String line = readLine();
                if (line.contains(": " + text)) {
                    messages.add(line);
                }
            }
            return messages;
        }
    }
}

package coursework.chat;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

@Timeout(30)
class ChatClientTest {
    @Test
    void joinsChatsAndLeaves() throws IOException {
        try (ChatServer server = new ChatServer(0)) {
            Thread.ofPlatform().daemon().start(server::run);
            ByteArrayOutputStream screen = new ByteArrayOutputStream();
            // The first name is refused, so the client has to ask for another one.
            BufferedReader keyboard = new BufferedReader(new StringReader("two words\nana\nhello\nexit\nignored\n"));

            new ChatClient(keyboard, new PrintStream(screen, true, StandardCharsets.UTF_8))
                    .run("localhost", server.port());

            String output = screen.toString(StandardCharsets.UTF_8);
            assertTrue(output.contains(ChatProtocol.USERNAME_INVALID), output);
            assertTrue(output.contains("Welcome, ana!"), output);
            assertTrue(output.contains(" - ana: hello"), output);
            assertFalse(output.contains("ignored"), output);
        }
    }
}

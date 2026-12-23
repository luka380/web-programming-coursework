package coursework.chat;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.api.Test;

class MessageHistoryTest {
    @Test
    void keepsNewestMessagesInOrder() {
        MessageHistory history = new MessageHistory(3);
        assertEquals(List.of(), history.snapshot());

        history.add("1");
        history.add("2");
        assertEquals(List.of("1", "2"), history.snapshot());

        history.add("3");
        history.add("4");
        assertEquals(List.of("2", "3", "4"), history.snapshot());
    }
}

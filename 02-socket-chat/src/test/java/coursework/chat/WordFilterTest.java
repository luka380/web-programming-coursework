package coursework.chat;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.api.Test;

class WordFilterTest {
    @Test
    void masksWordsOfAnyLength() {
        WordFilter filter = new WordFilter(List.of("a", "no", "sta", "word"));

        assertEquals("n* s** w***", filter.mask("no STA Word"));
    }

    @Test
    void treatsBlockedWordsAsPlainText() {
        assertEquals("$* abc", new WordFilter(List.of("$.")).mask("$. abc"));
    }
}

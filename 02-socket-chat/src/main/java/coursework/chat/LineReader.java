package coursework.chat;

import java.io.IOException;
import java.io.Reader;

/** Reads lines without keeping more than a fixed number of characters, however long a line is. */
class LineReader {
    private final Reader in;
    private final int maxLength;

    LineReader(Reader in, int maxLength) {
        this.in = in;
        this.maxLength = maxLength;
    }

    /**
     * Returns the next line, or null at the end of the stream. The rest of a line that is too long is
     * skipped, and the returned text is then exactly one character longer than the maximum.
     */
    String readLine() throws IOException {
        StringBuilder line = new StringBuilder();
        int next;
        while ((next = in.read()) != '\n') {
            if (next == -1) {
                return line.isEmpty() ? null : line.toString();
            }
            if (next != '\r' && line.length() <= maxLength) {
                line.append((char) next);
            }
        }
        return line.toString();
    }
}

package coursework.chat;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.locks.ReadWriteLock;
import java.util.concurrent.locks.ReentrantReadWriteLock;

/** Thread-safe ring buffer that keeps only the most recent messages. */
class MessageHistory {
    private final String[] messages;
    private final ReadWriteLock lock = new ReentrantReadWriteLock();
    private int next;
    private int size;

    MessageHistory(int capacity) {
        messages = new String[capacity];
    }

    void add(String message) {
        lock.writeLock().lock();
        try {
            messages[next] = message;
            next = (next + 1) % messages.length;
            size = Math.min(size + 1, messages.length);
        } finally {
            lock.writeLock().unlock();
        }
    }

    /** Returns the stored messages, oldest first. */
    List<String> snapshot() {
        lock.readLock().lock();
        try {
            List<String> result = new ArrayList<>(size);
            int oldest = (next - size + messages.length) % messages.length;
            for (int i = 0; i < size; i++) {
                result.add(messages[(oldest + i) % messages.length]);
            }
            return result;
        } finally {
            lock.readLock().unlock();
        }
    }
}

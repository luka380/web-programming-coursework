package coursework.defense;

import java.time.Duration;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.concurrent.BrokenBarrierException;
import java.util.concurrent.Callable;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * Simulates students defending their homework during a session of limited length.
 * Each student is a task that goes either to the professor, who takes students in pairs,
 * or to the assistant, who takes them one at a time.
 */
public class DefenseSimulation {
    private static final int DEFAULT_STUDENT_COUNT = 100;
    private static final int MAX_STUDENT_COUNT = 10_000;
    private static final int THREAD_COUNT = 20;
    private static final Duration SESSION_LENGTH = Duration.ofSeconds(5);

    enum Examiner { PROFESSOR, ASSISTANT }

    /** One finished defense. Arrival and start are measured from the beginning of the session. */
    record Defense(String thread, long arrivalMillis, Examiner examiner, long startMillis, long durationMillis,
                   int score) {
    }

    private final Duration sessionLength;
    private final Random random = new Random();
    private final CyclicBarrier professorPair = new CyclicBarrier(2);
    private final Object assistant = new Object();
    private final ConcurrentLinkedQueue<Defense> defenses = new ConcurrentLinkedQueue<>();
    private long sessionStart;

    DefenseSimulation(Duration sessionLength) {
        this.sessionLength = sessionLength;
    }

    public static void main(String[] args) throws InterruptedException {
        List<Defense> defenses = new DefenseSimulation(SESSION_LENGTH).run(parseStudentCount(args));
        System.out.println("Students graded: " + defenses.size());
        System.out.printf("Average score: %.2f%n", averageScore(defenses));
    }

    static int parseStudentCount(String[] args) {
        if (args.length == 0) {
            System.out.println("No student count given, using " + DEFAULT_STUDENT_COUNT);
            return DEFAULT_STUDENT_COUNT;
        }
        try {
            int count = Integer.parseInt(args[0]);
            if (count >= 0 && count <= MAX_STUDENT_COUNT) {
                return count;
            }
        } catch (NumberFormatException e) {
            // Reported below, together with numbers that are out of range.
        }
        System.out.printf("The student count must be a number from 0 to %d, using %d%n",
                MAX_STUDENT_COUNT, DEFAULT_STUDENT_COUNT);
        return DEFAULT_STUDENT_COUNT;
    }

    static double averageScore(List<Defense> defenses) {
        return defenses.stream().mapToInt(Defense::score).average().orElse(0);
    }

    /** Runs one session and returns the defenses that finished before it ended. */
    List<Defense> run(int studentCount) throws InterruptedException {
        ExecutorService threadPool = Executors.newFixedThreadPool(THREAD_COUNT);
        Callable<Void> student = this::attendDefense;

        sessionStart = System.nanoTime();
        // invokeAll interrupts every student who has not finished when the session ends.
        threadPool.invokeAll(Collections.nCopies(studentCount, student),
                sessionLength.toMillis(), TimeUnit.MILLISECONDS);
        threadPool.shutdown();
        threadPool.awaitTermination(1, TimeUnit.SECONDS);
        return List.copyOf(defenses);
    }

    private Void attendDefense() {
        try {
            Thread.sleep(random.nextInt(1000));
            long arrival = elapsedMillis();

            if (random.nextBoolean()) {
                professorPair.await();
                defend(arrival, Examiner.PROFESSOR);
            } else {
                synchronized (assistant) {
                    defend(arrival, Examiner.ASSISTANT);
                }
            }
        } catch (InterruptedException | BrokenBarrierException e) {
            // The session ended before this student was graded, so the student is not counted.
        }
        return null;
    }

    private void defend(long arrival, Examiner examiner) throws InterruptedException {
        long start = elapsedMillis();
        long duration = 500 + random.nextInt(501);
        Thread.sleep(duration);

        Defense defense = new Defense(
                Thread.currentThread().getName(), arrival, examiner, start, duration, 5 + random.nextInt(6));
        defenses.add(defense);
        System.out.printf("%s | arrived: %d ms | examiner: %s | started: %d ms | duration: %d ms | score: %d%n",
                defense.thread(), arrival, examiner.name().toLowerCase(Locale.ROOT), start, duration, defense.score());
    }

    private long elapsedMillis() {
        return TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - sessionStart);
    }
}

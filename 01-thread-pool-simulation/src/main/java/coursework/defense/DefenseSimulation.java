package coursework.defense;

import java.util.Collections;
import java.util.Random;
import java.util.concurrent.BrokenBarrierException;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * Simulates students defending their homework during a five-second session.
 * Each student is a task that goes either to the professor, who takes students in pairs,
 * or to the assistant, who takes them one at a time.
 */
public class DefenseSimulation {
    private static final int DEFAULT_STUDENT_COUNT = 100;
    private static final int THREAD_COUNT = 20;
    private static final int SESSION_SECONDS = 5;

    private final Random random = new Random();
    private final CyclicBarrier professorPair = new CyclicBarrier(2);
    private final Object assistant = new Object();

    private long sessionStart;
    private int totalScore;
    private int gradedStudents;

    public static void main(String[] args) throws InterruptedException {
        new DefenseSimulation().run(parseStudentCount(args));
    }

    private static int parseStudentCount(String[] args) {
        if (args.length == 0) {
            System.out.println("No student count given, using " + DEFAULT_STUDENT_COUNT);
            return DEFAULT_STUDENT_COUNT;
        }
        try {
            return Math.max(0, Integer.parseInt(args[0]));
        } catch (NumberFormatException e) {
            System.out.println("Invalid student count, using " + DEFAULT_STUDENT_COUNT);
            return DEFAULT_STUDENT_COUNT;
        }
    }

    private void run(int studentCount) throws InterruptedException {
        ExecutorService threadPool = Executors.newFixedThreadPool(THREAD_COUNT);
        Callable<Void> student = this::attendDefense;

        sessionStart = System.currentTimeMillis();
        // invokeAll interrupts every student who has not finished when the session ends.
        threadPool.invokeAll(Collections.nCopies(studentCount, student), SESSION_SECONDS, TimeUnit.SECONDS);
        threadPool.shutdown();
        threadPool.awaitTermination(1, TimeUnit.SECONDS);

        printSummary();
    }

    private Void attendDefense() {
        try {
            Thread.sleep(random.nextInt(1000));
            long arrivalTime = elapsedMillis();

            if (random.nextBoolean()) {
                professorPair.await();
                defend(arrivalTime, "professor");
            } else {
                synchronized (assistant) {
                    defend(arrivalTime, "assistant");
                }
            }
        } catch (InterruptedException | BrokenBarrierException e) {
            // The session ended before this student was graded, so the student is not counted.
        }
        return null;
    }

    private void defend(long arrivalTime, String examiner) throws InterruptedException {
        long defenseStart = elapsedMillis();
        long duration = 500 + random.nextInt(501);
        Thread.sleep(duration);

        int score = 5 + random.nextInt(6);
        addScore(score);

        System.out.printf("%s | arrived: %d ms | examiner: %s | started: %d ms | duration: %d ms | score: %d%n",
                Thread.currentThread().getName(), arrivalTime, examiner, defenseStart, duration, score);
    }

    private long elapsedMillis() {
        return System.currentTimeMillis() - sessionStart;
    }

    private synchronized void addScore(int score) {
        totalScore += score;
        gradedStudents++;
    }

    private synchronized void printSummary() {
        double average = gradedStudents > 0 ? (double) totalScore / gradedStudents : 0;
        System.out.println("Students graded: " + gradedStudents);
        System.out.printf("Average score: %.2f%n", average);
    }
}

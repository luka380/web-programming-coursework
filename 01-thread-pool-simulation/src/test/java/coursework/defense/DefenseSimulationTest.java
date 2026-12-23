package coursework.defense;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import coursework.defense.DefenseSimulation.Defense;
import coursework.defense.DefenseSimulation.Examiner;
import java.time.Duration;
import java.util.Comparator;
import java.util.List;
import org.junit.jupiter.api.Test;

class DefenseSimulationTest {
    private static final int MAX_DEFENSE_MILLIS = 1_000;
    /** Time the machine may need to schedule threads that are ready to run. */
    private static final int SLACK_MILLIS = 200;

    @Test
    void followsTheRulesOfTheSession() throws InterruptedException {
        int sessionMillis = 3_500;
        int students = 60;

        long start = System.nanoTime();
        List<Defense> defenses = new DefenseSimulation(Duration.ofMillis(sessionMillis)).run(students);
        long elapsedMillis = Duration.ofNanos(System.nanoTime() - start).toMillis();

        assertTrue(elapsedMillis < sessionMillis + 1_500, "The session must be cut off when its time runs out");
        assertFalse(defenses.isEmpty());
        assertTrue(defenses.size() < students, "20 threads cannot examine 60 students in this time");
        for (Defense defense : defenses) {
            assertTrue(defense.score() >= 5 && defense.score() <= 10);
            assertTrue(defense.durationMillis() >= 500 && defense.durationMillis() <= MAX_DEFENSE_MILLIS);
            assertTrue(defense.arrivalMillis() <= defense.startMillis());
        }
        assertAssistantTakesOneAtATime(startedWith(defenses, Examiner.ASSISTANT));
        assertProfessorTakesPairs(startedWith(defenses, Examiner.PROFESSOR), sessionMillis);
    }

    @Test
    void emptySessionHasNoDefenses() throws InterruptedException {
        List<Defense> defenses = new DefenseSimulation(Duration.ofSeconds(5)).run(0);

        assertEquals(List.of(), defenses);
        assertEquals(0, DefenseSimulation.averageScore(defenses));
    }

    @Test
    void averagesScores() {
        List<Defense> defenses = List.of(
                new Defense("a", 0, Examiner.PROFESSOR, 0, 500, 5),
                new Defense("b", 0, Examiner.PROFESSOR, 0, 500, 10));

        assertEquals(7.5, DefenseSimulation.averageScore(defenses));
    }

    @Test
    void readsStudentCount() {
        assertEquals(30, DefenseSimulation.parseStudentCount(new String[] {"30"}));
        assertEquals(0, DefenseSimulation.parseStudentCount(new String[] {"0"}));
        assertEquals(100, DefenseSimulation.parseStudentCount(new String[] {}));
        assertEquals(100, DefenseSimulation.parseStudentCount(new String[] {"many"}));
        assertEquals(100, DefenseSimulation.parseStudentCount(new String[] {"-5"}));
        assertEquals(100, DefenseSimulation.parseStudentCount(new String[] {"2000000000"}));
    }

    private static List<Defense> startedWith(List<Defense> defenses, Examiner examiner) {
        return defenses.stream()
                .filter(defense -> defense.examiner() == examiner)
                .sorted(Comparator.comparingLong(Defense::startMillis))
                .toList();
    }

    private static void assertAssistantTakesOneAtATime(List<Defense> defenses) {
        for (int i = 1; i < defenses.size(); i++) {
            Defense previous = defenses.get(i - 1);
            assertTrue(defenses.get(i).startMillis() >= previous.startMillis() + previous.durationMillis(),
                    "The assistant examined two students at once: " + defenses);
        }
    }

    private static void assertProfessorTakesPairs(List<Defense> defenses, int sessionMillis) {
        for (Defense defense : defenses) {
            // Near the end of the session, one student of a pair can finish while the other is cut off.
            if (defense.startMillis() + MAX_DEFENSE_MILLIS + SLACK_MILLIS < sessionMillis) {
                long startedTogether = defenses.stream()
                        .filter(other -> Math.abs(other.startMillis() - defense.startMillis()) <= SLACK_MILLIS)
                        .count();
                assertTrue(startedTogether >= 2, "The professor examined a student alone: " + defense);
            }
        }
    }
}

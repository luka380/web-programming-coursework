# Thread Pool Simulation

Simulates students defending their homework during a five-second session. Twenty threads run the students as tasks. Each student arrives within the first second of their task and goes to one of two examiners at random:

- **Professor**: takes students in pairs, so a student waits at a `CyclicBarrier` until a second one arrives. Several pairs can be examined at the same time.
- **Assistant**: takes one student at a time, enforced with a lock.

A defense lasts between 0.5 and 1 second and ends with a score from 5 to 10. When the five seconds run out, unfinished students are interrupted and not counted. The program then prints how many students were graded and their average score.

## Run

```bash
mvn -q compile exec:java -Dexec.args="30"
```

Run the tests with `mvn test`. They check a short real session: the assistant never takes two students at once, the professor never takes one alone, and the session ends on time.

## Settings

| Setting | Where | Default |
| --- | --- | --- |
| Number of students | First program argument, from 0 to 10,000 | 100, also used if the value is not valid |

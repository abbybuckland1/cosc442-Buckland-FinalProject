# Performance Analysis Using JMH

## 1. Tool Selection

JMH (Java Microbenchmark Harness) is an OpenJDK tool used
to measure Java code performance.

I selected JMH because performance and speed is important in video
games. I also want to ensure that refactoring complex
methods does not negatively affect performance.

JMH uses repeated executions, JVM warmup, and separate
JVM processes to obtain more reliable measurements.

## 2. Integration and Use of AI

I used Codex to investigate JMH and integrate it as a
separate Maven project in the benchmarks directory.

I reviewed the generated code to ensure that:
- Benchmark scenarios were meaningful.
- Game state was reset when necessary.
- Fixed random seeds were used for consistency.
- Expected behavior was validated before measurement.
- Existing production code and tests were preserved.

## 3. Benchmark Selection

I initially selected pathfinding and visibility because
they are frequently used during gameplay.

I then used Codex to analyze cyclomatic complexity (CCM)
using JaCoCo and selected three additional methods that
would benefit from refactoring.

| Method | CCM | Branch Coverage |
|---|---:|---:|
| MoveCommand.execute | 21 | 27.5% |
| MonsterAi.takeTurn | 21 | 0% |
| Combat.attackWith | 19 | 0% |

These methods were selected because of their high
complexity, low coverage, and importance to gameplay.

## 4. Benchmark Files

| File | Purpose |
|---|---|
| pom.xml | Configures JMH and Maven |
| GameplayFixture.java | Creates controlled game sessions |
| PathfinderBenchmark.java | Measures navigation performance |
| FieldOfViewBenchmark.java | Measures visibility performance |
| MoveCommandBenchmark.java | Measures movement and interactions |
| MonsterAiBenchmark.java | Measures monster behavior |
| CombatBenchmark.java | Measures combat performance |

## 5. Initial Performance Baseline

### Configuration

- Java 17
- JMH 1.37
- 2 JVM forks
- 3 warmup iterations per fork
- 5 measurement iterations per fork
- 1 second per iteration
- 17/17 scenarios completed
- Total runtime: 4 minutes and 44 seconds

### Results

| Method | Scenario | Average (us/op) | Error |
|---|---|---:|---:|
| Combat.attackWith | Nonlethal melee | 0.143 | 0.023 |
| Combat.attackWith | Lethal melee | 0.218 | 0.009 |
| FieldOfView.compute | Open room, radius 1 | 0.203 | 0.005 |
| FieldOfView.compute | Open room, radius 8 | 4.898 | 0.797 |
| FieldOfView.compute | Wall-heavy, radius 1 | 0.216 | 0.026 |
| FieldOfView.compute | Wall-heavy, radius 8 | 2.310 | 0.119 |
| MonsterAi.takeTurn | Sleeping | 0.100 | 0.007 |
| MonsterAi.takeTurn | Wandering | 0.449 | 0.047 |
| MonsterAi.takeTurn | Pursuit | 0.705 | 0.024 |
| MonsterAi.takeTurn | Blocked pursuit | 1.012 | 0.112 |
| MoveCommand.execute | Open step | 0.088 | 0.004 |
| MoveCommand.execute | Blocked step | 0.051 | 0.005 |
| MoveCommand.execute | Open door | 0.039 | 0.003 |
| MoveCommand.execute | Bump attack | 0.153 | 0.008 |
| Pathfinder.findPath | Open room | 4.689 | 0.083 |
| Pathfinder.findPath | Closed door | 4.841 | 0.141 |
| Pathfinder.findPath | Unreachable | 2.288 | 0.073 |

Results are measured in microseconds per operation.
Error represents the 99.9% confidence interval margin.

## 6. Findings

- Larger visibility radii required more processing time.
- Closed-door navigation was the slowest pathfinding scenario.
- Blocked pursuit was the slowest monster behavior.
- Lethal attacks took approximately 52% longer than
  nonlethal attacks.
- Bump attacks were the slowest movement scenario.

All average execution times were below five microseconds.
No obvious performance concerns were identified in the
scenarios tested.

## 7. Quality Workflow

JMH is integrated into GitHub Actions to automatically
generate performance reports.

I will compare performance before and after refactoring
alongside CCM, coverage, and regression test results.

No strict performance thresholds will be enforced.

## 8. Limitations

- Benchmarks use fixed maps and random seeds.
- Not all gameplay scenarios are represented.
- Repeated game session creation may indirectly affect results.
- Benchmarks do not measure overall gameplay responsiveness.
- Local and GitHub Actions environments may produce
  different results.

## 9. Evidence and References

- testresults/jmh-initial-baseline.json
- GitHub Issue #14
- https://github.com/openjdk/jmh
- https://openjdk.org/projects/code-tools/jmh/
- https://www.jacoco.org/jacoco/trunk/doc/counters.html
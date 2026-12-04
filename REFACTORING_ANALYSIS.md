# Refactoring Analysis (#13): Created by Codex (I gave it a prompt)

## Selection and changes

The three methods run during exploration and combat. Each had a JaCoCo cyclomatic complexity (CCM) of at least 19 and combined several gameplay decisions in one method. Existing JUnit tests and JMH scenarios provided a baseline for checking the refactor.

| Method | Why it was selected and what changed | CCM before → after | Private helpers and their CCM |
|---|---|---:|---|
| `MoveCommand.execute()` | Movement handles collisions, interactions, and turn costs. Extracted confused direction selection, bump attacks, and terrain movement so the order of interactions is easier to follow. | 21 → 8 | `chooseDirection` 3, `bumpAttack` 3, `moveOnTerrain` 10 |
| `MonsterAi.takeTurn()` | Turn setup and state transitions shared one method. Extracted regeneration and a handler for each state so the turn sequence and state rules can be read independently. | 21 → 9 | `regenerate` 4, `takeSleepingTurn` 4, `takeWanderingTurn` 2, `takeHuntingTurn` 3, `takeFleeingTurn` 4 |
| `Combat.attackWith()` | Attack resolution has several gameplay side effects. Extracted event signaling, defender reactions, and death handling so their order is visible in the entry point. | 19 → 7 | `signalAttack` 7, `reactToAttack` 4, `handleDeath` 4 |

The refactor redistributed complexity into smaller, more maintainable methods. The same gameplay decisions remain, with their execution order, random draws, and public interfaces preserved. Suspected defects were deferred to Task 6.

## Quality checks

| Check | Before | After |
|---|---:|---:|
| JUnit | 268 passed | 268 passed |
| JaCoCo project line coverage | 48.00% | 48.15% |
| JaCoCo project branch coverage | 42.66% | 42.69% |
| PIT mutation coverage | 1,290/5,196 detected (25%) | 1,301/5,208 detected (25%) |
| PIT test strength | 63% | 63% |
| SpotBugs | 48 findings | Same 48 findings, zero in the edited classes |

Across each entry point and its extracted helpers, covered branches were 24/40 → 25/40 for movement, 32/37 in both AI runs, and 32/36 in both combat runs. PIT recorded 1,282 → 1,294 mutants killed by tests. It also counted four timeouts in each run and four → three memory errors, all outside the edited classes.

## JMH performance

JMH 1.37 ran on Java 17 with two JVM forks per scenario, three one-second warmup iterations, and five one-second measurement iterations per fork. The clean snapshots isolated the three class changes. Times are means ± 99.9% confidence interval margins in µs/op.

| Scenario | Before | After |
|---|---:|---:|
| Move · Open step | 0.115 ± 0.011 | 0.114 ± 0.007 |
| Move · Blocked step | 0.063 ± 0.005 | 0.060 ± 0.003 |
| Move · Open door | 0.055 ± 0.018 | 0.052 ± 0.003 |
| Move · Bump attack | 0.235 ± 0.089 | 0.206 ± 0.020 |
| AI · Sleeping | 0.166 ± 0.080 | 0.141 ± 0.027 |
| AI · Wandering | 0.580 ± 0.020 | 0.577 ± 0.085 |
| AI · Pursuit | 0.904 ± 0.054 | 0.955 ± 0.127 |
| AI · Blocked pursuit | 1.148 ± 0.050 | 1.186 ± 0.082 |
| Combat · Nonlethal melee | 0.195 ± 0.035 | 0.218 ± 0.050 |
| Combat · Lethal melee | 0.285 ± 0.038 | 0.301 ± 0.029 |

The intervals overlapped for all ten scenarios, leaving the observed timing differences inconclusive. [Clean baseline JSON](testresults/jmh-issue13-before.json) · [Clean refactored JSON](testresults/jmh-issue13-after.json)

I now have evidence that I substantially reduced the complexity of three important methods without detecting a significant performance regression. That's a meaningful software quality improvement.

## Remaining limitations

- JUnit missed the bump-attack helper and the random direction draw for confused movement. JMH validated the reachable bump attack in both runs.
- The benchmarks use fixed maps and seeds and measure individual operations. Performance across a full playthrough remains unmeasured.
- GitHub Actions results were unavailable during local verification.

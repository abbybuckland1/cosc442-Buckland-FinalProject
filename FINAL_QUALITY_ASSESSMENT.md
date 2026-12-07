# Final Software Quality Assessment

## Purpose

The purpose of this assessment is to compare the final version
of The Halls of 7800 with the original version. The same quality
tools were used to measure improvements and identify remaining
weaknesses and risks.

## Baseline vs. Final Results

| Metric | Initial | Final |
|---|---:|---:|
| Passing JUnit tests | 14 | 351 |
| Failing JUnit tests | 0 | 0 |
| Overall coverage | 28.13% | 57.28% |
| Statement coverage | 30.50% | 57.42% |
| Branch coverage | 20.60% | 53.21% |
| Mutation score | 9% | 37% |
| Test strength | 40% | 77% |
| SpotBugs warnings | 48 | 43 |
| SpotBugs warning density | 5.50 | 4.86 |
| Quality CI workflow | Failed | Passed |

Overall, the application showed significant improvements in
test coverage, test effectiveness, reliability, and static
analysis results. All 351 tests passed, and both the Quality
and Performance Benchmarks workflows passed.

## Testing and Coverage Improvements

A total of 337 new JUnit tests were added throughout this project.
Testing focused on important gameplay areas such as movement,
turn scheduling, combat, monster behavior, inventory, item usage,
and saving and continuing.

Statement coverage increased by 26.92 percentage points, and
branch coverage increased by 32.61 percentage points. Boundary-value,
combinatorial, and regression testing helped cover behavior that
was not tested in the original application.

Mutation coverage increased from 9% to 37%, and test strength
increased from 40% to 77%. This shows that the tests are not only
executing more code but are also becoming better at detecting faults.

Of the 5,289 generated mutants:
- 1,910 were killed by tests.
- 583 survived.
- 2,774 had no coverage.
- 10 timed out.
- 12 encountered memory errors.

Although PIT completed successfully, the timeouts and memory
errors remain a limitation of the mutation testing results.

Combat, movement, and other core gameplay areas showed significant
improvement. However, persistence, quests, and progression still
need more testing. The app and UI packages remain at 0% automated
coverage and rely on manual testing.

While the results show significant improvement, they do not
guarantee that the application is free of defects.

## Maintainability and Static Analysis

Three complex gameplay methods were refactored into smaller,
more focused methods to make the code easier to understand,
test, and maintain.

| Method | Before Refactoring | After Refactoring |
|---|---:|---:|
| MoveCommand.execute | 21 | 8 |
| MonsterAi.takeTurn | 21 | 9 |
| Combat.attackWith | 19 | 7 |

These cyclomatic complexity measurements show that the
individual methods became less complex after refactoring.

SpotBugs warnings decreased from 48 to 43, even though the
amount of code increased.

The remaining warnings include:
- 23 constructor exception warnings
- 18 internal representation warnings
- 1 integer division warning
- 1 odd-number checking warning

No high-priority warnings were reported. However, the remaining
warnings should be investigated in future work.

GameSession also remains a highly coupled class with many
responsibilities, making it an important area for future
maintainability improvements.

## Reliability and Defect Resolution

All five bugs reported by beta users were resolved:

- Poison being applied when attacks were fully absorbed by shields.
- Gold being lost when purchasing items with a full inventory.
- Incorrect counting of stacked quest items.
- Incorrect game state when saving and continuing.
- Trapdoors allowing players to bypass living guardians.

Three additional defects were discovered and resolved involving
diagonal movement, confused movement, and stun duration.

Regression tests were added to verify each fix and help prevent
the same defects from occurring again.

The shrine altar feature and Rate My Professors Easter egg
were also implemented and verified through automated tests
and manual gameplay.

These improvements made the application more reliable.
However, not every possible gameplay scenario has been tested,
and several lower-priority defects remain open for future work.

## Performance

JMH was introduced as a new software quality tool to measure
the performance of important gameplay operations.

A total of 17 benchmark scenarios were created covering
movement, combat, monster AI, pathfinding, and field of view.

Performance was measured before and after refactoring three
complex gameplay methods. The results showed no clear evidence
of a performance regression following refactoring.

The Performance Benchmarks workflow also passed after the
final feature implementation.

A separate final local benchmark comparison was not performed.
The benchmarks measure individual gameplay operations rather
than the performance of the entire application.

Detailed benchmark results can be found in PERFORMANCE_ANALYSIS.md
and REFACTORING_ANALYSIS.md.

## Remaining Risks and Future Improvements

Although the application has improved significantly, several
areas still need further work.

- App and UI have no automated test coverage.
- Persistence, quests, and progression need additional testing.
- Over half of the generated mutants have no test coverage.
- 43 SpotBugs warnings remain.
- GameSession remains highly coupled and complex.
- PIT still encounters timeouts and memory errors.
- Older save recordings involving shrine drops may behave
  differently with the new shrine feature.
- Full end-to-end gameplay has not been verified.

The following GitHub Issues remain open for future work:

- #20: Water movement costs when swapping with companions.
- #21: Haste and slow effect cancellation.
- #22: Incorrect inventory slot messages.
- #23: Inconsistent gold inventory checks.
- #24: Blinded monster vision.
- #25: Monster fleeing threshold.

These issues were deferred to focus on higher-priority defects
and quality improvements.

Future work should focus on increasing test effectiveness,
improving UI and persistence testing, resolving remaining
defects, and reducing coupling.

## Overall Quality Assessment

The final version of The Halls of 7800 is significantly
better tested and more reliable than the original version.

The largest improvements were in code coverage, mutation
testing, defect resolution, and automated quality checks.
The refactoring also made important gameplay methods easier
to understand and maintain.

All five reported beta bugs were resolved, along with three
additional defects discovered during testing.

I believe the application is in a better position for release.
However, additional testing and investigation of the remaining
issues would be necessary before recommending a full release.

The quality workflow established throughout this project
will also make it easier to maintain and improve the
application in the future.
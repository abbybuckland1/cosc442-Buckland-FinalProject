# Static Analysis (#3): Created with Codex (I gave it a prompt)

## SpotBugs findings

| Warning type | Before | After | Resolution or reason retained |
|---|---:|---:|---|
| `MS_PKGPROTECT` | 3 | 0 | Made the Atrium, Sanctum, and Orientation layout arrays private. Their accessors return defensive copies so callers cannot replace rows in the shared templates or affect later floor loads. Layout contents stayed the same. |
| `DCN_NULLPOINTER_EXCEPTION` | 1 | 0 | `CommandCodec.decode()` checks for a null token and missing required operands, then catches `IllegalArgumentException` for parse failures. Malformed input retains token context, and unexpected null failures inside decoding can surface directly. Existing replay tokens retain their meaning. |
| `CT_CONSTRUCTOR_THROW` | 24 | 24 | Many constructors deliberately reject invalid arguments. Keep that validation. The possibility of partial initialization in subclassable classes remains a review item for individual constructors. |
| `EI_EXPOSE_REP` | 12 | 12 | Some getters intentionally return live state or JavaFX nodes. Other accessors, including the scheduler and message log, still expose mutation more broadly than read-only callers need. Narrower interfaces require a caller review. |
| `EI_EXPOSE_REP2` | 6 | 6 | Sharing the live session, JavaFX stage, and equipped inventory objects is intentional. The title screen's retained achievements and high-score objects still merit an ownership review before introducing snapshots. |
| `ICAST_IDIV_CAST_TO_DOUBLE` | 1 | 1 | Intentional. The symbol legend uses an integer column index before converting it to a pixel coordinate. Fractional division would shift entries within a column. |
| `IM_BAD_CHECK_FOR_ODD` | 1 | 1 | Intentional. Pillar placement checks oddness only for nonnegative offsets inside a room. |
| **Total** | **48** | **44** | Four findings resolved through code changes. Zero suppressions or new warnings. |

The layout change protects future floor loads from accidental mutation. Explicit decoder validation separates bad replay input from unexpected programming errors. The new tests verify layout isolation, valid and legacy token decoding, and malformed tokens.

## Quality measurements

The comparison uses the clean Java 17 issue #13 baseline and the clean Java 17 issue #3 run.

| Check | Before | After |
|---|---:|---:|
| JUnit | 268 passed | 304 passed |
| JaCoCo project line coverage | 48.15% | 48.48% |
| JaCoCo project branch coverage | 42.69% | 43.23% |
| PIT mutation coverage | 1,301/5,208 detected (25%) | 1,318/5,215 detected (25%) |
| PIT test strength | 63% | 63% |
| SpotBugs warnings | 48 | 44 |

PIT XML recorded 1,294 → 1,311 mutants killed by tests. The detected totals also include four timeouts and three memory errors in each run. The new layout tests killed all three copy-related mutants.

## Remaining risks and limitations

- Constructor initialization and mutable-object ownership remain open quality concerns where callers or subclasses can bypass intended boundaries. Changing those contracts requires a focused review.
- The results cover local static analysis and automated tests. GitHub Actions results were unavailable for review.
- Gameplay defects are deferred to Task 6.

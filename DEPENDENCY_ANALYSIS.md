# TASK 3: Prioritize and Plan Quality Improvements

## 1. Initial Quality Baseline

| Finding | Result | Reason for Improvement |
|---|---|---|
| JUnit tests | 14/14 passed | More gameplay scenarios need to be tested. |
| Statement coverage | 30.50% | Much of the code remains untested. |
| Branch coverage | 20.60% | Many decisions and alternative behaviors remain untested. |
| Mutation coverage | 9% | Existing tests detect very few introduced faults. |
| Test strength | 40% | Tests need stronger assertions and better test cases. |
| SpotBugs | 48 warnings | Potential defects and maintainability issues need investigation. |
| Cyclomatic complexity | Several complex methods identified | Complex methods require more thorough testing and may benefit from refactoring. |

### Conclusions

- Increase coverage in classes that affect important gameplay functionality.
- Improve test effectiveness using meaningful assertions, boundary-value testing, and combinatorial testing.
- Investigate surviving mutants to identify weaknesses in existing tests.
- Address significant SpotBugs warnings.
- Investigate opportunities to simplify complex methods.

## 2. Beta-User Reports

| Reported Bug | Why It Matters | Priority |
|---|---|---|
| Shield doesn't stop poison | Incorrect combat and status effect behavior. | Medium |
| Lost gold buying from Conover | Players lose gold without receiving an item. | High |
| Archivist only counts one page | Prevents quest completion. | High |
| Continue restores incorrect game state | Players may lose progress or resume in an incorrect state. | High |
| Fell past a guardian | Allows players to bypass required gameplay progression. | High |

The reported bugs suggest that combat, inventory, quests,
save/resume, and floor progression need additional testing.

I plan to investigate all five bugs and add regression
tests for confirmed defects.

## 3. Personal Investigation

During my initial gameplay testing and code review, I found:

- Basic movement, combat, inventory, and save/resume worked correctly in the scenarios tested.
- Quest journal text gets cut off in smaller windows.
- GameSession handles many different gameplay responsibilities, making it more difficult to maintain.
- GameSession, UseItemCommand, and Traps contain complex methods with low coverage.
- Traps appears to allow floor transitions without checking whether a guardian is alive.

These findings support prioritizing gameplay reliability,
testing, and maintainability over minor visual issues.

## 4. AI Analysis

### Gameplay Testing Priorities

The AI recommends testing the turn loop first. Almost
everything the player does goes through GameSession.
It determines whether an action costs a turn, updates
effects and hunger, lets monsters act, and refreshes
what the player can see. A bug here can affect the
entire run.

| Priority | What to Test | Why It Matters |
|---|---|---|
| 1. Movement and turn order | Walking into a wall costs no turn. Valid moves cost the expected time. Monsters act in the correct order. | Movement is the most common action during exploration. |
| 2. Combat and monster behavior | Monsters respect walls and doors. Damage and status effects are applied correctly. Defeated monsters stop acting and grant rewards once. | MonsterAi and Combat have zero initial line coverage. |
| 3. Stairs and victory | Living bosses block descent. Returning to a floor preserves its state. Returning to the Atrium with the Diploma wins the game. | Broken floor transitions could prevent game completion. |
| 4. Items and save/resume | Items and charges are consumed correctly. Resuming restores the same turn, health, inventory, and floor state. | Incorrect item behavior or save state can affect player progress. |

### Dependency and Coupling Analysis

| Class | Depends On | Used By |
|---|---|---|
| GameSession | 49 | 38 |
| GameView | 48 | 1 |
| Player | 14 | 28 |
| Floor | 6 | 29 |
| Monster | 8 | 25 |
| UseItemCommand | 31 | 2 |
| MoveCommand | 26 | 2 |
| MonsterAi | 24 | 2 |

GameSession is the most connected class. Floor and Player
are shared by many systems, so defects in these classes
could affect several areas of gameplay.

MoveCommand and UseItemCommand contain many different
behaviors, making them good candidates for focused
testing.

TurnScheduler also deserves attention because it controls
the timing of normal gameplay turns, even though it has
relatively few dependencies.

### Bottom-Up Testing Order

The AI recommends testing classes in the following order:

1. Independent rules for terrain, traps, and action results.
2. Coordinates, floor traversal, visibility, and inventory.
3. Turn scheduling, combat rules, and monster behavior.
4. Complete gameplay turns through GameSession.
5. Floor transitions, save/resume, and the user interface.

This approach helps establish reliable foundational
behavior before testing more complex interactions.

### AI Investigation of Reported Bugs

The AI analyzed the source code to identify the likely
root causes of all five reported bugs.

| Fix Order | Bug | Likely Root Cause | Classes Involved |
|---|---|---|---|
| 1 | Incorrect save/resume state | Stunned turns are not recorded. | GameSession, ReplayRunner |
| 2 | Lost gold during purchases | Gold and shop stock are removed before checking inventory capacity. | Shop, Inventory |
| 3 | Incorrect quest progress | Item stacks are counted instead of individual items. | QuestLog, Conversations |
| 4 | Guardian bypass | Trapdoors do not check for living guardians before changing floors. | Traps, StairsCommand |
| 5 | Poison through shielding | Status effects are determined using damage before shield absorption. | CombatResolver |

The AI recommends fixing save/resume and shop transactions
first because these defects can permanently affect a
player's run.

### Additional AI Findings

MoveCommand may allow diagonal interactions with locked
doors and NPCs through blocked corners. This will be
investigated during movement testing.

The AI findings are based on source code analysis.
The dependency counts and suspected defects still need
verification. Gameplay frequency was estimated rather
than measured through profiling.

## 5. Final Prioritization and Implementation Plan

Based on the initial quality baseline, beta-user reports,
personal investigation, and AI analysis, I have selected
the following areas for improvement.

Priority is based on gameplay impact, existing testing
weaknesses, class dependencies, and code complexity.

| Priority | Area | Classes to Focus On | Planned Improvements | Reason | GitHub Issue |
|---|---|---|---|---|---|
| High | Movement and turn order | GameSession, MoveCommand, TurnScheduler, Floor, Position, Direction | Test movement boundaries, collisions, diagonal interactions, action costs, and turn order. | Affects nearly every gameplay action. | #10 |
| High | Combat and monster behavior | Combat, CombatResolver, MonsterAi, EffectManager, Monster, Player | Test damage, monster behavior, status effects, death, and rewards. | Important gameplay functionality with low coverage. | #11 |
| High | Inventory and item usage | Inventory, UseItemCommand, Item, Player | Test capacity, stacking, equipment, and item usage. | Low coverage and complex item behavior. | #12 |
| High | Save/resume defect | GameSession, ReplayRunner, RunRecord | Investigate and fix missing stunned-turn recordings. | Can cause incorrect saved gameplay state. | #5 |
| High | Shop defect | Shop, Inventory | Investigate and fix unsuccessful purchases. | Players can permanently lose resources. | #6 |
| High | Quest defect | QuestLog, Conversations | Investigate and fix stacked item counting. | Prevents quest completion. | #7 |
| High | Guardian bypass defect | Traps, StairsCommand | Verify and enforce guardian restrictions. | Allows unintended floor progression. | #8 |
| High | Test effectiveness | Prioritized gameplay classes | Investigate surviving mutants and improve assertions. | 9% mutation coverage and 40% test strength. | #2 |
| Medium | Shielding defect | CombatResolver | Investigate and fix poison through shielding. | Incorrect combat behavior. | #9 |
| Medium | Maintainability | `MoveCommand.execute()`, `MonsterAi.takeTurn()`, `Combat.attackWith()` | Extract private helpers while preserving gameplay behavior. | These frequently used methods had baseline CCM values of 21, 21, and 19. See [Refactoring Analysis](REFACTORING_ANALYSIS.md). | #13 |
| Medium | Static analysis | Classes identified by SpotBugs | Investigate and address significant warnings. | 48 initial warnings. | #3 |
| Medium | New quality tool | To be determined | Investigate and integrate a new quality tool. | Improve the existing quality assessment process. | #14 |
| Low | User interface | GameView | Investigate minor visual issues if time permits. | Limited impact on gameplay. | Not currently planned |

Testing will follow a bottom-up approach where practical,
using boundary-value, equivalence partitioning, combinatorial,
regression, and mutation-guided testing.

GitHub Issues will be updated and closed as improvements
are implemented, tested, and verified. Additional issues
will be created as needed throughout the project.

## 6. Planned Order of Work

1. Investigate and integrate a new software quality tool.
2. Improve foundational gameplay tests.
3. Improve movement, combat, and inventory testing.
4. Investigate and fix reported defects in the following order:
   - Incorrect save/resume state (#5)
   - Lost gold during purchases (#6)
   - Incorrect quest progress (#7)
   - Guardian bypass (#8)
   - Poison through shielding (#9)
5. Improve test effectiveness using PIT mutation results.
6. Address significant SpotBugs warnings and improve maintainability.
7. Implement the selected feature and Easter egg.
8. Perform the final quality assessment.
9. Complete the final project presentation.

Priorities and the order of work may change as additional
defects and quality weaknesses are discovered.

## 7. Success Criteria

- All existing and newly added JUnit tests pass.
- Statement and branch coverage improve from the baseline.
- Mutation coverage and test strength improve.
- Significant SpotBugs warnings are investigated and addressed where appropriate.
- Fixed defects have regression tests.
- Code maintainability improves where practical.
- The selected feature and Easter egg work correctly.
- GitHub Actions continues to run successfully.
- Final quality results are compared against the initial baseline.
- Any remaining defects, weaknesses, and risks are documented.
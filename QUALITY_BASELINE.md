# Initial Software Quality Baseline

## 1. JUnit 5 Testing

- **Total tests:** 14
- **Tests passed:** 14
- **Tests failed:** 0
- **Pass rate:** 100%
- **Maven build:** Successful

All existing tests passed.

## 2. Continuous Integration

The initial GitHub Actions workflow failed because the
Maven Wrapper did not have executable permission in
the Linux environment.

A GitHub Issue was created to document this problem.

## 3. Code Coverage

- **Overall coverage:** 28.13%
- **Statement coverage:** 30.50% (1,847/6,056)
- **Branch coverage:** 20.60% (665/3,228)

## 4. Mutation Testing
- **Number of classes:** 114
- **Line coverage:** 29% (1,749/6,005)
- **Mutation coverage:** 9% (442/5,196)
- **Test strength:** 40% (442/1,115)
- **Total mutations generated:** 5,196
- **Total mutations killed:** 442
- **Mutations with no coverage:** 4,081
- **Build:** Successful

## 5. Static Analysis: spot bugs
- Lines of code analyzed: 8,729
- Classes analyzed: 172
- Packages analyzed: 14
- Total warnings: 48
- High-priority warnings: 0
- Medium-priority warnings: 48
- Warning density: 5.50 per 1,000 lines of code
- Bad practice: 24
- Malicious code vulnerability: 21
- Dodgy code: 3

-Many of these warnings involve constructors throwing exceptions and classes exposing mutable internal objects. Other warnings include catching NullPointerException, potential loss of precision from integer division, incorrect odd-number checking for negative numbers, and mutable static fields.


## 6. Manual Gameplay Testing: me actually playing the game
Difficulty: Undergraduate
Game seed: 575279154

Functionality tested:
- Game startup and player movement
- Character interactions and quest registration
- Dropping, picking up, and using items
- Collision detection and opening doors
- Moving between dungeon floors
- Combat, experience, and kill tracking
- Healing potions
- Saving and continuing before and after combat

One minor issue was discovered where quest journal text
gets cut off in smaller windows. Maximizing the window
resolves this issue. Not that big of a deal. 

Overall, basic gameplay functionality worked as expected.
However, testing was limited to the Atrium and the first
dungeon floor. More targeted testing is needed to
investigate the reported bugs in BUGS.md.

## 7. Code Quality and Maintainability

-I would say the code is pretty well organized with documentation.
-I checked a few classes such as GameSession, UseItemCommand, and Traps and there are a few methods with high cyclomatic complexity. I'm sure there is more classes with the same issues. However, these classes should be looked at because they are very important for gameplay. 

## 8. Initial Strengths, Weaknesses, and Risks
### Strengths
- All 14 existing tests pass.
- Maven builds successfully.
- Good code organization and documentation.
- Basic gameplay works correctly.

### Weaknesses
- Low statement and branch coverage.
- Low mutation coverage and test strength.
- 48 SpotBugs warnings.
- GitHub Actions fails.
- High complexity in several methods.

### Risks
- Undetected bugs due to insufficient testing.
- Complex code makes maintenance difficult.
- Changes could introduce new defects.
- Lack of working automated CI checks.

### Limitations
- Limited manual gameplay testing.
- PIT reported a timeout.
- CCM scores have not been verified.
- Dependency scores were not measured.
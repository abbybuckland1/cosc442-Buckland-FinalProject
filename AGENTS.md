# Agent Instructions

## Build and Test Environment

- The Halls of 7800 is a Java 17 project using Maven and JUnit 5.
- Use the Maven Wrapper (.\mvnw.cmd) in the VS Code PowerShell terminal.
- Run .\mvnw.cmd test to execute the JUnit tests.

## Quality Checks

- Run relevant JUnit 5 tests, code coverage, PIT mutation testing, and SpotBugs before considering quality-related work complete.
- Use .\mvnw.cmd org.pitest:pitest-maven:mutationCoverage for PIT mutation testing.
- Use .\mvnw.cmd spotbugs:spotbugs for SpotBugs.
- Write meaningful tests with clear assertions rather than tests that only increase coverage.
- Add regression tests when fixing defects.
- Run JMH benchmarks when modifying performance-sensitive
  gameplay methods.
- Compare benchmark results before and after refactoring.
- Investigate potential performance regressions.
- Do not enforce strict performance thresholds.
- Use Java 17 for consistent benchmark comparisons.

## Code Changes

- Preserve existing functionality unless a change is explicitly requested.
- Never weaken, remove, or disable existing tests simply to make the build pass.
- Clearly identify production-code changes and obtain human approval before making them.
- Keep modifications limited to the requested task.
- Preserve existing documentation and update it when necessary.

## Git and Human Review

- Follow the process outlined in QUALITY_WORKFLOW.md.
- Identify defects and quality concerns that should be tracked through GitHub Issues.
- Reference relevant issue numbers in suggested commit messages.
- Do not automatically commit, push, merge, or close issues.
- Review GitHub Actions results when available.
- Summarize all modified files, quality-check results, and remaining concerns for human review before the work is considered complete.

## Code Simplicity and Human Understanding

- Use simple Java syntax whenever possible.
- Follow the Arrange, Act, Assert testing structure.
- Include // Arrange, // Act, and // Assert comments.
- Avoid unnecessarily complex helper methods.
- Prioritize readable tests with meaningful assertions.
- Explain unfamiliar syntax and new methods in simple terms.
- Explain exactly what production code was changed and why.
- Make sure I understand the changes before approving them.
- Do not rewrite existing tests just to simplify them.
- Follow the approach documented in AI_USAGE.md.
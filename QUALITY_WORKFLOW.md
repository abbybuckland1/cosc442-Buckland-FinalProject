# Quality Engineering Workflow

## Github Issues

1. Create an issue describing the problem or improvement.
2. Assign appropriate labels.
3. Create a separate branch for significant changes.
4. Implement changes and run relevant quality checks locally.
5. Commit changes with descriptive messages referencing the issue.
6. Create a pull request for changes made on separate branches.
7. Verify GitHub Actions results before merging.
8. Document the results and close the issue after verification.

## AI Agent Instructions

- AGENTS.md defines the build environment, quality checks,
  code change guidelines, and human review requirements.

## Continuous Integration

GitHub Actions automatically runs on pushes and pull requests.

The workflow:
- Sets up Java 17 and the Maven Wrapper.
- Runs JUnit 5 regression tests.
- Generates and uploads JaCoCo coverage reports.
- Runs PIT mutation testing and uploads results.
- Runs SpotBugs static analysis and uploads results.

Quality reports are reviewed to monitor improvements
and identify potential regressions.
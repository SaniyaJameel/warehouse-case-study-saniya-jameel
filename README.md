## About the assignment

You will find the tasks of this assignment on [CODE_ASSIGNMENT](java-assignment/CODE_ASSIGNMENT.md) file

The implementation is described in [SOLUTION.md](java-assignment/SOLUTION.md); the case study answers are in [CASE_STUDY.md](case-study/CASE_STUDY.md).

## Build and test

```sh
cd java-assignment
./mvnw verify
```

This compiles the project, runs all tests on an in-memory database (no Docker needed) and fails
if line coverage is below 80%. The coverage report is written to
`java-assignment/target/jacoco-report/index.html`. The same command runs in GitHub Actions
(`.github/workflows/ci.yml`).

## About the code base

Some of this code here is based on https://github.com/quarkusio/quarkus-quickstarts



# Maintainer Notes - Intentional Code-Quality Exercises

DevTrack API is the target repository for **NightOwl AI**, an autonomous technical-debt remediation
system. A small number of methods were deliberately written in a clumsy but **functionally correct**
way so that automated analysis and remediation have something realistic to find.

These notes describe the exercises **as written by the maintainers**. They are not SonarQube findings.
Which of them SonarQube actually reports depends on the server version and quality profile, so run a
real analysis (see the README) and treat its output as the source of truth. The "Likely rule family"
column is only a hint for where to look.

## Ground rules for remediation

- Behaviour must not change. Every method below is pinned by tests (`MapperTest`, `ProjectServiceTest`,
  `TaskServiceTest` and the controller integration tests). `mvn clean verify` must stay green.
- There are no security issues, broken authentication or failing tests among the exercises.
- Only the isolated methods listed here are intentionally weak. Everything else is meant to be clean,
  so any new finding elsewhere is genuine.

## Exercises

### 1. Duplicate formatting logic in nested branches

| | |
|---|---|
| **Class / method** | `com.nightowl.devtrack.service.ProjectMapper#buildSummary(String, long, long)` |
| **Issue** | Two sibling branches (`completed == 0` and the partial-progress case) build the exact same string, and the logic is nested in an unnecessary `else { if ... }`. |
| **Likely rule family** | Identical branch bodies, collapsible nested `if`, cognitive complexity. |
| **Expected improvement** | Merge the identical branches, remove the redundant nesting, use early returns. Result: three outcomes (no tasks / all done / `x of y`). Output strings must stay identical. |
| **Covered by** | `MapperTest#buildSummary_formatsEveryProgressCase` |

### 2. Unnecessary complexity: if/else chain over an enum

| | |
|---|---|
| **Class / method** | `com.nightowl.devtrack.service.TaskMapper#toStatusLabel(TaskStatus)` |
| **Issue** | Maps an enum to a display label with a mutable local variable and a five-way `if / else if` chain, including an `"Unknown"` fallback that only a `null` status can reach. |
| **Likely rule family** | Prefer `switch` expression on enums, needless mutable variable, cognitive complexity. |
| **Expected improvement** | Replace by a `switch` expression (or a `label` field on `TaskStatus`). Keep `null` returning `"Unknown"`. |
| **Covered by** | `MapperTest#toStatusLabel_returnsDisplayLabel`, `MapperTest#toStatusLabel_nullStatus_returnsUnknown` |

### 3. Redundant conditional logic

| | |
|---|---|
| **Class / method** | `com.nightowl.devtrack.service.ProjectService#validateDateRange(LocalDate, LocalDate)` |
| **Issue** | Compares a boolean to the literal `true`, has an `else { return; }` that does nothing, and nests two `if` statements that can be one condition. |
| **Likely rule family** | Redundant boolean literal, redundant jump, collapsible `if`. |
| **Expected improvement** | `if (start != null && end != null && end.isBefore(start)) { throw ...; }`. The exception type and message stay the same. |
| **Covered by** | `ProjectServiceTest#createProject_endDateBeforeStartDate_throwsBusinessRuleViolation`, `ProjectServiceTest#validateDateRange_acceptsMissingOrOrderedDates` |

### 4. Repeated string literal and duplicated lookup

| | |
|---|---|
| **Class / methods** | `com.nightowl.devtrack.service.TaskService#getTask`, `#updateTask`, `#updateTaskStatus`, `#deleteTask` |
| **Issue** | Each method repeats `findById(id).orElseThrow(() -> new ResourceNotFoundException("Task not found with id: " + id))`: the same message literal four times and the same lookup four times. |
| **Likely rule family** | Duplicated string literals, duplicated code blocks. |
| **Expected improvement** | Extract a private `findTaskOrThrow(Long id)` that uses `ResourceNotFoundException.forId("Task", id)`, exactly as `ProjectService#findProjectOrThrow` already does for projects. The message text (`Task not found with id: <id>`) must not change. |
| **Covered by** | `TaskServiceTest#getTask_unknownId_throwsNotFound`, `TaskControllerIntegrationTest#getTask_unknownId_returns404` and the other not-found tests |

## Reference: what "clean" looks like in this code base

`ProjectService#findProjectOrThrow`, `TaskService#validateDueDate` and `TaskStatus#allowedTransitions`
show the intended style. NightOwl results can be compared against them.

## After a remediation run

1. `mvn clean verify` passes with the same number of tests (or more).
2. `git diff` touches only the methods above plus, optionally, new tests.
3. Public API, DTO shapes, HTTP status codes and error messages are unchanged.

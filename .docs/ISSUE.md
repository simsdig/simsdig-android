# Issue Standardization Guide (YouTrack)

This guide applies whenever a new issue is created in the **AND** (Android) project on YouTrack, to keep tickets consistent, readable, and easy to trace back to the commit/PR that resolved them. See also [`CONTRIBUTING.md`](../CONTRIBUTING.md) for the commit & PR conventions that reference the issue numbers from here.

---

## 1. Custom Fields

Every issue in the `AND` project has 4 required custom fields:

| Field | Available values | Notes |
|---|---|---|
| **Type** | `Milestone`, `Task`, `Subtask`, `Bug` | See selection rules in section 2 |
| **Priority** | `Show-stopper`, `Critical`, `Major`, `Normal`, `Minor` | See guide in section 6 |
| **Stage** | `To Do`, `In Progress`, `Done`, `Canceled` | Workflow status, see section 7 |
| **Assignee** | user login (e.g. `fauzan`) | Always set once work starts |

---

## 2. Issue Types

### Milestone
Used for large features / epics that will be broken down into multiple Tasks. One Milestone = one umbrella of work (example: "Implement CBT (Ujian) Feature in Android App — Student Flow").

- Always the **parent issue** for its child Tasks (use `parent for` / `subtask of` links).
- Summary describes the feature, not a single actionable step.

### Task
The most common unit of work — a Task should ideally be completable in one work session/PR. Used for both new features and small bug fixes (this project does **not** strictly separate Task vs Bug; `Bug` is used when you want to flag that this is a regression/defect rather than new work).

- If part of a Milestone, link it as `subtask of` the relevant Milestone.
- If blocked by another issue (API not ready, etc.), use a `depends on` link.

### Subtask
Used when a Task needs to be broken down further into smaller steps that each need to be worked on/tracked separately. Rarely used — most work stops at the Task level.

### Bug
Used when reporting a defect in a feature that is **already live in production/previously completed** (a regression), not for gaps in a feature still under active development (that stays `Task`).

---

## 3. Summary (Title)

- English, active voice, descriptive — not just a screen name.
- Format: `<Verb> <object/screen> <short context>`
- Good examples:
  - `Build "List My Exams" screen and Ujian navigation entry`
  - `Tell the user their account is not registered when social sign-in is rejected`
  - `Build QR code scanner for session attendance verification`
- Avoid generic titles like "Fix bug" or "Update screen" with no context.

---

## 4. Description Template

Fill the **Description** field with Markdown, using the sections below.

### 4.1 Template for Milestone

```markdown
## Goals
One-paragraph summary: what feature is being built, for whom, and why (including any backend/API already available as a dependency).

## Scope
- List of sub-features/screens included in this milestone
- ...

Explicitly out of scope: state what is DELIBERATELY excluded, and who/where it's handled instead (e.g. "handled via the web admin").

## Definition of Done
- [ ] Milestone-level completion criteria (usually one line per major sub-feature)
- [ ]  ...

## Timeline
Target: <date or "No fixed deadline">

## Dependencies
- <backend/Core issue code, e.g. CR-422> — <short title, status>
```

### 4.2 Template for Task / Bug / Subtask

```markdown
## Context (Why)
Why this work needs to exist. Explain the real problem, the relevant API contract (endpoint, request/response, error codes), or the current incorrect behavior. If there's an unconfirmed assumption about the backend, state it explicitly here.

## Actions (What)
1. Concrete steps to take, in order and actionable.
2. Name the specific endpoint, permission/ability key (e.g. `take:exam`), or module (`:feature:xxx`) involved.
3. ...

## Definition of Done
- [ ] Criteria that can be objectively checked (verifiable via a green build, manual test, or reading the code)
- [ ] ...
- [ ] Depends on: <other issue, if any>
```

> For a **Bug**, replace the first section with `## Context (Why)` describing the repro steps + expected vs. actual behavior; the rest stays the same.

---

## 5. Definition of Done Rules

- Every item must be **verifiable** (checkable via a green build, manual testing, or reading the code) — not an opinion statement.
- The last item may explicitly list a dependency on another issue if there's a blocker.
- Don't check off items in the description yourself — completion is reported via a **comment** (see section 8); the `Stage` field is the source of truth.

---

## 6. Priority Guide

| Priority | When to use |
|---|---|
| `Show-stopper` | App crashes / is completely unusable, blocking release |
| `Critical` | A core flow (login, attendance, exam, etc.) is broken/unusable, but the app still runs |
| `Major` | An important feature is broken, or a new feature has high urgency, without blocking the app |
| `Normal` | Default for most Tasks/Bugs |
| `Minor` | Cosmetic, rare edge case, nice-to-have |

---

## 7. Workflow Stage

`To Do` → `In Progress` → `Done` (or `Canceled` if abandoned/not pursued).

- Move to `In Progress` when coding actually starts, not when the issue is created.
- Move to `Done` only after a green build (at minimum, compile the relevant module) and the closing implementation-summary comment (section 8) is written. If runtime verification isn't possible yet (needs a physical device, etc.), it may still go `Done`, but **explicitly state** what remains unverified in the comment.

---

## 8. Closing Comment Convention

Every issue moved to `Done` must have a closing comment containing:

1. Implementation summary: what was built/changed, following which module's pattern (e.g. "mirrors `:feature:calendar` conventions").
2. Verification status: build/compile result (`:feature:xxx:compileDebugKotlin`, etc.), unit tests if any.
3. Unexpected findings during the work (an assumption that turned out wrong, an incidental fix outside the original scope) — with the commit hash if it's a separate commit.
4. What is **not** yet verified (e.g. "remaining verification is a real-device end-to-end test").

Short example (real style from AND-36):

> Implementation already existed (commit `688c7a1`...), covering all DoD items: ... However, the QR payload parser assumed X — this was flagged as an unconfirmed guess. Cross-checked against the finalized backend contract (CR-225): the actual format is Y. Fixed in commit `37f7ad8`... Moving Stage to Done — remaining verification is a real-device end-to-end scan, which I can't do from here.

---

## 9. Linking Issues

- Milestone ↔ Task: link `parent for` / `subtask of`.
- A Task that requires another issue to be done first (Core API, another Android issue): link `depends on` / `is required for`.
- References to Core (backend) project issues use their original code (e.g. `CR-422`) — don't translate them into `AND-`.

---

## 10. Relationship to Commits & PRs

- The issue number **must** appear in the PR title: `type(scope): description #AND-ID` (see `CONTRIBUTING.md`).
- Commit messages don't need to include the issue number, but the PR title does.
- One Task issue should ideally map to one PR. If it needs to be split across multiple PRs, explain why in the issue comments.

---

## Reference

Real issues already following this standard: `AND-46` (Milestone), `AND-47` (Task, with a full closing comment), `AND-36` (Bug/Task with an incidental finding), `AND-45` (Task from an explicit API contract).

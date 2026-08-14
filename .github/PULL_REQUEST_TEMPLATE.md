<!--
PR title: type(scope): description #AND-ID   — e.g. feat(cbt): adopt the exam attempt reset change #AND-96
Full workflow: CONTRIBUTING.md
-->

## Scope

YouTrack: #AND-ID

## Changes

- What changed?
- Why is it needed?

## How to Test

1. Steps to verify this change.
2. E.g. open the login screen, enter a wrong email, tap submit.

## Checklist

- [ ] `appVersionCode` raised by 1 in `build_info.gradle.kts`
- [ ] `CHANGELOG` block added on top for that versionCode, one line per ticket, ticket id first
- [ ] App run and diff self-reviewed
- [ ] Branch is in sync with `develop`, no conflicts
- [ ] PR title contains `#AND-ID`

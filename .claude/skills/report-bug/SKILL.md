---
name: report-bug
description: 'Files a bug into YouTrack project SG in the format the team agreed on, pulled live from KB article SG-A-1 ("Cara Melaporkan Bug"). Use whenever someone reports something broken in the Android app rather than asking for a change — "ada error", "lapor bug", "aplikasinya nutup sendiri", "tombolnya nggak jalan", a pasted stack trace or logcat, a screen recording, an `E-xxxxxx` code on screen — and invoke it yourself the moment that conversation starts, without waiting to be asked. Covers the duplicate check, the evidence a mobile report needs and where it comes from in this app, the English issue body, Type, Platform and Priority, and the fact that Android has no hotfix branch.'
argument-hint: "[what broke, e.g. 'presensi masuk gagal, muncul E-170093']"
allowed-tools: Read, Grep, Glob, AskUserQuestion, mcp__youtrack__get_article, mcp__youtrack__search_issues, mcp__youtrack__create_issue, mcp__youtrack__get_issue_fields_schema, mcp__youtrack__get_issue, mcp__youtrack__link_issues
---

# /report-bug — File a bug in YouTrack

**The article is the format; this file is only the route to it.** Start by reading it:
`mcp__youtrack__get_article` with `articleId: SG-A-1`. The team edits it, so nothing here restates it.
If the article cannot be fetched, stop and say so rather than writing from memory.

The reporter is usually not a developer. Ask for what is missing in Indonesian, one thing at a time.

## 1. Before filing

- The bug must reproduce: force close the app, open it again, try a second time (article, section 1).
- Search for a duplicate: `mcp__youtrack__search_issues` with `project: SG Type: Bug Platform: Android`
  plus the failing action and any error code. A match means link it in the conversation and stop.
- One report, one bug.

## 2. Where an Android report's fields come from

The article lists the fields; this is where each one comes from on this app.

| Field | Source |
|---|---|
| App version and build | Pengaturan > Aplikasi > SIMSDIG on the phone, or `./gradlew -q printAppVersion` for a local build. Say which app: **SIMSDIG** (Play, the school's live server) or **SIMSDIG Dev** (staging) |
| Device | model and Android version (Pengaturan > Tentang ponsel) |
| Error code | the `E-xxxxxx` on screen. The digits are the identity (`ApiErrorCode` ignores the prefix); the meaning is in the Core repository under `src/shared/errors/codes/` |
| Evidence | a screen recording, always; `adb logcat` around the moment when the reporter is a developer |
| Environment | Production or Staging follows the app above; name the school chosen in the picker |

## 3. Create it

Read the field schema (`mcp__youtrack__get_issue_fields_schema` for `SG`), then
`mcp__youtrack__create_issue` with **Type = Bug**, **Platform = Android**, and the Priority the
article's table gives. Report the id and URL back.

Two things in the article that are easy to miss on Android: a Show-stopper or Critical bug is **not a
hotfix** here, because the hotfix route is for web and backend only; on Android it becomes an expedited
normal release (section 5). A bug found while QA regresses a release gets its link in the release
thread on Discord and its fix PR targets `release/x.y.z` (section 7).

---
name: write-issue
description: 'Writes a Feature or Task issue in YouTrack project SG the way KB article SG-A-2 decides, read live. Use before any Android change starts — "buat issue", "bikin tiket", "we need an issue for" — and invoke it yourself the moment work is about to begin without an issue, because the branch takes the issue id. Something broken is a Bug: use `report-bug`.'
argument-hint: "[what the change is, e.g. 'show the weekly schedule in presensi']"
allowed-tools: Read, Grep, Glob, AskUserQuestion, mcp__youtrack__get_article, mcp__youtrack__search_issues, mcp__youtrack__create_issue, mcp__youtrack__get_issue, mcp__youtrack__get_issue_fields_schema, mcp__youtrack__update_issue, mcp__youtrack__link_issues
---

# /write-issue — Write a Feature or Task issue

**The article is the format; this file only routes you to it.** Read it first:
`mcp__youtrack__get_article`, `articleId: SG-A-2`. If it cannot be fetched, stop and say so.

## 1. Before writing

- Something broken is a **Bug**: switch to `report-bug` (SG-A-1).
- A change to a feature needs its KB article to exist and already describe the change (SG-A-5,
  "Aturan membuat fitur"). Find it under SG-A-5's children and read it. If the article does not carry
  the behaviour yet, say so: the article is updated first, and not by this skill.
- Search for a duplicate: `mcp__youtrack__search_issues` with `project: SG Platform: Android` plus
  keywords, resolved issues included. A match means link it in the conversation and stop.
- One issue per outcome, not per layer (SG-A-2 section 3).

## 2. Write it

Apply the article's sections 2 to 7 in order; Platform is `Android` here. The example in section 8 is
the bar for specificity. Everything in English.

Read the field schema (`mcp__youtrack__get_issue_fields_schema` for `SG`) and create the issue with
Type, Platform, Priority and Assignee set. A new issue starts in To Do; it moves to Development when
the branch is cut (SG-A-7), not now.

If the change needs a Core API change, link this issue **depends on** the Core issue (section 10).

## 3. Verify, then report

Fetch the issue back with `mcp__youtrack__get_issue` and check every rule in sections 2 to 7; fix a
miss with `mcp__youtrack__update_issue`. Then report the id, the URL and the branch name `SG-<id>`.

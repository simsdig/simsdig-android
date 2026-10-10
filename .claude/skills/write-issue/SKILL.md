---
name: write-issue
description: 'Writes a Feature or Task issue in YouTrack project SG in the shape the team agreed on, pulled live from KB article SG-A-2 ("Cara Membuat Issue"). Use before any Android change is started — "buat issue", "bikin tiket", "tulis task", "we need an issue for", a plan that ends in a branch — and invoke it yourself when work is about to begin without an issue, because the branch takes the issue id. Covers the duplicate check, Type, the title form, the five body sections, Platform and Priority, the depends-on link for API contract changes, and the line-by-line check against the article after creation. Something broken is a Bug and goes through `report-bug` instead.'
argument-hint: "[what the change is, e.g. 'show the weekly schedule in presensi']"
allowed-tools: Read, Grep, Glob, AskUserQuestion, mcp__youtrack__get_article, mcp__youtrack__search_issues, mcp__youtrack__create_issue, mcp__youtrack__get_issue, mcp__youtrack__get_issue_fields_schema, mcp__youtrack__update_issue, mcp__youtrack__link_issues
---

# /write-issue — Write a Feature or Task issue

**The article is the format; this file is only the route to it.** Start by reading it:
`mcp__youtrack__get_article` with `articleId: SG-A-2`. The team edits it, so nothing here restates it.
If the article cannot be fetched, stop and say so rather than writing from memory.

## 1. Before writing

- Something broken is a **Bug**: switch to `report-bug` (SG-A-1).
- A change to a feature needs its KB article to exist and already describe the change (SG-A-5,
  "Aturan membuat fitur"). Find it under SG-A-5's children and read it. If the article does not carry
  the behaviour yet, say so: the article is updated first, and not by this skill.
- Search for a duplicate: `mcp__youtrack__search_issues` with `project: SG Platform: Android` plus
  keywords, resolved issues included. A match means link it in the conversation and stop.
- One issue per outcome, not per layer (SG-A-2 section 3).

## 2. Write it

Work through the article's sections in order and apply each one to this issue: the title (section 2),
Type (3), Platform (4), which is `Android` in this repository, Priority (5), and the body template
with its five sections, their order, the blank lines between them, and what Acceptance Criteria and
QA each address (7). The example in section 8 is the bar for specificity. Everything in English.

Read the field schema (`mcp__youtrack__get_issue_fields_schema` for `SG`) and create the issue with
Type, Platform, Priority and Assignee set. A new issue starts in To Do; it moves to Development when
the branch is cut (SG-A-7), not now.

If the change needs a Core API change, link this issue **depends on** the Core issue (section 10).

## 3. Verify, then report

Fetch the issue back with `mcp__youtrack__get_issue` and check it against the article **line by
line**: every rule in sections 2 to 7 either holds, or you fix the issue with
`mcp__youtrack__update_issue`. Done means every rule holds, not "looks right". Then report the id and
the URL, and name the branch it gives: `SG-<id>`.

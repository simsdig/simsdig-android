#!/usr/bin/env python3
"""Release notes and Discord notices for .github/workflows/ci.yml (SG-745).

Ported from the Groovy helpers at the end of the Jenkinsfile the workflow replaced. Everything here
reads the event payload and the environment, never a value pasted into a shell line: a pull request
title is free text anyone with a pull request can write, and a backtick in it must stay a backtick.

    pipeline.py subject                  what QA searches a build by: the ticket, PR number or branch
    pipeline.py notes <changes-file>     the release notes App Tester shows, on stdout
    pipeline.py discord-qa               the QA channel notice of one distributed build
    pipeline.py discord-build            the build notice of the whole run

The two Discord commands are reporting only, never a gate: they print a warning and exit 0 on any
failure, so a Discord outage or a missing webhook never turns a run red.
"""

import json
import os
import re
import subprocess
import sys
import urllib.parse
import urllib.request
from datetime import datetime, timezone

STAGING = "Server: staging (STAGING - SMAN 1 Samarinda)"


def env(name, default=""):
    return os.environ.get(name) or default


def event():
    with open(os.environ["GITHUB_EVENT_PATH"], encoding="utf-8") as f:
        return json.load(f)


def pull_request():
    return event().get("pull_request")


def gh_api(path):
    out = subprocess.run(["gh", "api", path], check=True, capture_output=True, text=True).stdout
    return json.loads(out)


def run_url():
    return f"{env('GITHUB_SERVER_URL')}/{env('GITHUB_REPOSITORY')}/actions/runs/{env('GITHUB_RUN_ID')}"


# --- Release notes -------------------------------------------------------------------------------


def split_ticket(title, branch):
    """The ticket from the end of the PR title (`... #SG-116`), else from the branch (`SG-116`)."""
    title = title.strip()
    match = re.match(r"^(.*?)\s*#([A-Z]+-\d+)$", title)
    if match:
        return match.group(2), match.group(1)
    match = re.match(r"^([A-Z]+-\d+)", branch)
    if match:
        return match.group(1), title
    return None, title


def plain_title(title):
    """`ci(build): post the App Tester link` → `Post the App Tester link`; SG-A-3 prefixes only."""
    text = re.sub(r"^[a-z]+(\([^)]*\))?!?:\s*", "", title, count=1)
    return text[:1].upper() + text[1:]


def subject():
    pr = pull_request()
    if not pr:
        return env("GITHUB_REF_NAME")
    ticket, _ = split_ticket(pr["title"], pr["head"]["ref"])
    return ticket or f"#{pr['number']}"


def heading():
    """`SG-117 Post the App Tester link to Discord` on a pull request, `Branch SG-117` otherwise."""
    pr = pull_request()
    if not pr:
        return f"Branch {env('GITHUB_REF_NAME')}"
    _, title = split_ticket(pr["title"], pr["head"]["ref"])
    return f"{subject()} {plain_title(title)}".strip()


def changes(path):
    """The `- SG-xxx ...` lines: what a pull request adds to the top CHANGELOG block, or the block."""
    try:
        with open(path, encoding="utf-8") as f:
            text = f.read().replace("\r", "").strip()
    except OSError:
        text = ""
    return text or "- No CHANGELOG lines for this version."


def short_sha():
    pr = pull_request()
    return (pr["head"]["sha"] if pr else env("GITHUB_SHA"))[:7]


def notes(path):
    """Written for the person about to test the build: the ticket first, because QA searches by it."""
    pr = pull_request()
    lines = [heading(), "", "What changed", changes(path), "", STAGING]
    if pr:
        lines.append(f"Commit {short_sha()}, PR #{pr['number']} into {pr['base']['ref']}")
        lines.append(pr["html_url"])
    else:
        lines.append(f"Commit {short_sha()} on {env('GITHUB_REF_NAME')}")
    print("\n".join(lines))


# --- Discord -------------------------------------------------------------------------------------


def safe(value):
    """Discord rejects an embed field whose value is empty."""
    text = (value or "").strip()
    return text or "-"


def clip(value, limit):
    return value if len(value) <= limit else value[: limit - 3] + "..."


def field(name, value, inline=True):
    return {"name": name, "value": clip(safe(value), 1024), "inline": inline}


def install_line(link):
    if link:
        return f"[Install from App Tester]({link})"
    return "Uploaded, but the App Tester link could not be read. Open App Tester to install."


def pull_request_field():
    """A masked link; a `[` or `)` in the title would end Discord's link early, so they are escaped."""
    pr = pull_request()
    if not pr:
        return None
    title = re.sub(r"([\[\]()])", r"\\\1", clip(pr["title"], 120))
    return field("Pull request", f"[{title}]({pr['html_url']})", inline=False)


def post(payload):
    # The webhook URL is a bearer token shaped like a URL: it arrives through the environment from a
    # secret and is never printed.
    url = env("DISCORD_WEBHOOK")
    if not url:
        print("[discord] No webhook is set for this channel; no message sent.")
        return False
    request = urllib.request.Request(
        url,
        data=json.dumps(payload).encode("utf-8"),
        # Discord's edge refuses urllib's default User-Agent.
        headers={"Content-Type": "application/json", "User-Agent": "simsdig-android-ci"},
        method="POST",
    )
    with urllib.request.urlopen(request, timeout=30) as response:
        response.read()
    return True


def discord_qa():
    """Which ticket, which version, and the link that installs it. Nobody is mentioned: tagging QA
    stays the developer's job (SG-A-7), and the link is what they send."""
    link = env("LINK")
    fields = [field("Install", install_line(link), inline=False)]
    pr_field = pull_request_field()
    if pr_field:
        fields.append(pr_field)
    description = f"SIMSDIG Dev {env('VERSION')}\n\n**What changed**\n{changes(env('CHANGES_FILE'))}"
    sent = post({
        "username": "GitHub Actions",
        "embeds": [{
            "title": clip(heading(), 250),
            "url": link or run_url(),
            "description": clip(description, 4000),
            "color": 3066993,
            "fields": fields,
            "footer": {"text": "Firebase App Distribution - group qa"},
        }],
    })
    if sent:
        print("[discord] Distribution announced to QA.")


COLOURS = {"success": 3066993, "failure": 15158332, "cancelled": 9807270}
MARKS = {"success": "OK", "failure": "FAILED", "cancelled": "CANCELLED"}


def previous_conclusion(run, pr):
    """How the last finished run of this pull request ended, a superseded (cancelled) one aside."""
    repo, run_id = env("GITHUB_REPOSITORY"), int(env("GITHUB_RUN_ID", "0"))
    branch = urllib.parse.quote(pr["head"]["ref"], safe="")
    runs = gh_api(
        f"repos/{repo}/actions/workflows/{run['workflow_id']}/runs"
        f"?event=pull_request&branch={branch}&status=completed&per_page=20"
    )["workflow_runs"]
    for earlier in runs:
        if earlier["id"] != run_id and earlier["conclusion"] != "cancelled":
            return earlier["conclusion"]
    return None


def took(run):
    started = run.get("run_started_at")
    if not started:
        return "-"
    seconds = int((datetime.now(timezone.utc) - datetime.fromisoformat(started.replace("Z", "+00:00"))).total_seconds())
    return f"{seconds // 60} min {seconds % 60} sec"


def discord_build():
    needs = json.loads(env("NEEDS", "{}"))
    results = {job: need.get("result") for job, need in needs.items()}
    failed = [job for job, result in results.items() if result == "failure"]
    if failed:
        result = "failure"
    elif "cancelled" in results.values():
        result = "cancelled"
    else:
        result = "success"

    repo, pr = env("GITHUB_REPOSITORY"), pull_request()
    try:
        run = gh_api(f"repos/{repo}/actions/runs/{env('GITHUB_RUN_ID')}")
    except Exception as err:  # noqa: BLE001 - reporting only
        print(f"[discord] Could not read this run: {err}")
        run = {}

    # Many pull requests are open at a time and every push to one builds. Announcing all of them is
    # how a channel gets muted, and a muted channel cannot report the failure it exists for. A branch
    # run always sends; a pull request sends only when it breaks or stops being broken.
    if pr and result == "success" and run:
        try:
            if previous_conclusion(run, pr) == "success":
                print("[discord] This pull request was already green; no message sent.")
                return
        except Exception as err:  # noqa: BLE001 - reporting only
            print(f"[discord] Could not read the previous run, sending anyway: {err}")

    sha = pr["head"]["sha"] if pr else env("GITHUB_SHA")
    commit_subject, author = "-", "-"
    try:
        commit = gh_api(f"repos/{repo}/commits/{sha}")["commit"]
        commit_subject = commit["message"].splitlines()[0]
        author = commit["author"]["name"]
    except Exception as err:  # noqa: BLE001 - reporting only
        print(f"[discord] No commit metadata: {err}")

    where = f"PR #{pr['number']} -> {pr['base']['ref']}" if pr else env("GITHUB_REF_NAME")
    fields = [
        field("Branch", where),
        field("Flavor", env("FLAVOR")),
        field("Took", took(run)),
    ]
    if failed:
        fields.append(field("Failed job", ", ".join(failed)))
    if env("PUBLISHED"):
        fields.append(field("Published", env("PUBLISHED")))
    if env("WARNING"):
        fields.append(field("Warning", env("WARNING"), inline=False))
    if env("DISTRIBUTED"):
        fields.append(field(
            "Distributed to App Tester, group qa",
            f"{env('DISTRIBUTED')}\n{install_line(env('LINK'))}",
            inline=False,
        ))
    fields.append(field("Commit", f"{sha[:7]} - {clip(commit_subject, 200)}", inline=False))
    fields.append(field("Author", author))
    pr_field = pull_request_field()
    if pr_field:
        fields.append(pr_field)

    sent = post({
        "username": "GitHub Actions",
        "embeds": [{
            "title": clip(f"{MARKS[result]} - {repo.split('/')[-1]} #{env('GITHUB_RUN_NUMBER')}", 250),
            "url": run_url(),
            "color": COLOURS[result],
            "fields": fields,
            "footer": {"text": "GitHub Actions"},
        }],
    })
    if sent:
        print(f"[discord] {result} announced.")


def main(argv):
    command = argv[1] if len(argv) > 1 else ""
    if command == "subject":
        print(subject())
    elif command == "notes":
        notes(argv[2])
    elif command in ("discord-qa", "discord-build"):
        try:
            discord_qa() if command == "discord-qa" else discord_build()
        except Exception as err:  # noqa: BLE001 - reporting only, never a gate
            print(f"::warning title=Discord::Could not send the Discord notice: {err}")
    else:
        sys.exit(f"usage: {argv[0]} subject | notes <changes-file> | discord-qa | discord-build")


if __name__ == "__main__":
    main(sys.argv)

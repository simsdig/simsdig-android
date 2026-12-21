#!/usr/bin/env python3
"""Unit test report for .github/workflows/ci.yml (SG-747).

    test_report.py [root]

Reads every JUnit XML Gradle wrote under `<module>/build/test-results/`, then names each failing test
twice: as an error annotation, on the test's source line when the file can be found, and as a row in
the job summary under the totals. It replaces mikepenz/action-junit-report, which the repository's
Actions policy no longer allows (only GitHub-owned actions, pinned to a SHA).

Reporting only, never a gate: the test step has already failed the run, and a run that failed before
any test ran has no XML, which is not a second failure. So this exits 0 whatever it finds.
"""

import glob
import os
import re
import sys
import xml.etree.ElementTree as ET

RESULTS = "/build/test-results/"
# GitHub shows at most this many error annotations per step. The summary lists every failure.
MAX_ANNOTATIONS = 10
MAX_MESSAGE = 1000


def escape_data(text):
    return text.replace("%", "%25").replace("\r", "%0D").replace("\n", "%0A")


def escape_property(text):
    return escape_data(text).replace(":", "%3A").replace(",", "%2C")


def cell(text):
    """One Markdown table cell: a single line, with no pipe to split it and no `<` read as HTML."""
    return " ".join(text.split()).replace("|", "\\|").replace("<", "&lt;").replace(">", "&gt;")


def source_of(xml_path, classname, root):
    """The test's source file, relative to the root, if it is where the module layout puts it."""
    module = xml_path.split(RESULTS, 1)[0]
    outer = classname.split("$", 1)[0]
    for source_set in ("test", "testDebug", "testDevelopmentDebug", "testProductionDebug"):
        for language in ("java", "kotlin"):
            for extension in ("kt", "java"):
                candidate = os.path.join(
                    module, "src", source_set, language, *outer.split(".")
                ) + "." + extension
                if os.path.isfile(candidate):
                    return os.path.relpath(candidate, root)
    return None


def line_in(trace, path):
    """The first line of the trace that points into the test's own file."""
    name = re.escape(os.path.basename(path))
    match = re.search(r"\(" + name + r":(\d+)\)", trace)
    return match.group(1) if match else None


def failures(root):
    total = failed = skipped = 0
    found = []
    pattern = os.path.join(root, "**", "build", "test-results", "**", "TEST-*.xml")
    for xml_path in sorted(glob.glob(pattern, recursive=True)):
        try:
            suite = ET.parse(xml_path).getroot()
        except ET.ParseError as error:
            print(f"::warning title=Test report::{escape_data(f'{xml_path}: {error}')}")
            continue
        for case in suite.iter("testcase"):
            total += 1
            if case.find("skipped") is not None:
                skipped += 1
                continue
            problem = case.find("failure")
            if problem is None:
                problem = case.find("error")
            if problem is None:
                continue
            failed += 1
            classname = case.get("classname", "")
            trace = problem.text or ""
            message = (problem.get("message") or trace.strip().split("\n", 1)[0]).strip()
            found.append(
                {
                    "module": os.path.relpath(xml_path.split(RESULTS, 1)[0], root),
                    "classname": classname,
                    "name": case.get("name", ""),
                    "message": message[:MAX_MESSAGE],
                    "trace": trace,
                    "xml": xml_path,
                }
            )
    return total, failed, skipped, found


def annotate(found, root):
    for failure in found[:MAX_ANNOTATIONS]:
        simple = failure["classname"].rsplit(".", 1)[-1]
        title = f"{simple} > {failure['name']}"
        properties = [f"title={escape_property(title)}"]
        path = source_of(failure["xml"], failure["classname"], root)
        if path:
            properties.insert(0, f"file={escape_property(path)}")
            line = line_in(failure["trace"], path)
            if line:
                properties.insert(1, f"line={line}")
        print(f"::error {','.join(properties)}::{escape_data(failure['message'] or 'Failed')}")


def summarize(total, failed, skipped, found):
    lines = [
        "### Unit tests",
        "",
        f"{total} tests, {failed} failed, {skipped} skipped.",
    ]
    if found:
        lines += ["", "| Module | Test | Failure |", "|---|---|---|"]
        for failure in found:
            simple = failure["classname"].rsplit(".", 1)[-1]
            lines.append(
                f"| {cell(failure['module'])} | {cell(simple + ' > ' + failure['name'])} "
                f"| {cell(failure['message'] or 'Failed')} |"
            )
    text = "\n".join(lines) + "\n"
    summary = os.environ.get("GITHUB_STEP_SUMMARY")
    if summary:
        with open(summary, "a", encoding="utf-8") as f:
            f.write(text)
    else:
        sys.stdout.write(text)


def main():
    root = os.path.abspath(sys.argv[1] if len(sys.argv) > 1 else ".")
    total, failed, skipped, found = failures(root)
    if total == 0:
        print("No test results: the run failed before any test ran.")
        return
    annotate(found, root)
    summarize(total, failed, skipped, found)


if __name__ == "__main__":
    main()

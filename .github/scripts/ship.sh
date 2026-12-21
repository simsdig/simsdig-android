#!/usr/bin/env bash
# Runs a Gradle task that ships a build (App Distribution, Play) and decides whether it shipped.
#
#     bash .github/scripts/ship.sh <log file> <gradle task>...
#
# Gradle runs with --continue, so a failed Crashlytics mapping upload, which only leaves that build's
# stack traces obfuscated, does not stop the APK or bundle from going out (SG-316). When that is the
# only failed task, this exits 0 with a warning, and writes `warning=` to the step's outputs for the
# Discord notice. Any other failed task, or a failure Gradle names no task for, fails the step. The
# upload cannot be retried later on its own, because every build stamps a fresh mapping id.
#
# The output is kept in the log file because the App Tester link exists only there, and so that
# this script can read which task failed.
set -uo pipefail

log="$1"
shift

./gradlew --continue "$@" 2>&1 | tee "$log"
status=${PIPESTATUS[0]}
[ "$status" -eq 0 ] && exit 0

failed="$(grep -oE "Execution failed for task '[^']+'" "$log" | sort -u)"
if [ -n "$failed" ] && ! grep -v ':uploadCrashlyticsMappingFile' <<< "$failed" | grep -q .; then
  message="Shipped, but Crashlytics did not receive the R8 mapping, so its crashes stay obfuscated."
  echo "::warning title=Crashlytics::$message"
  if [ -n "${GITHUB_OUTPUT:-}" ]; then
    echo "warning=$message" >> "$GITHUB_OUTPUT"
  fi
  exit 0
fi

exit "$status"

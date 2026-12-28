#!/usr/bin/env bash
# Run a Gradle command, retrying only transient dependency-download failures.
#
# A real build failure (Kotlin DSL error, compile error, failed test, lint
# violation) fails immediately. Retrying those just burns 10-20 minutes of
# runner time and hides the first error in a wall of repeated output.
#
# Tunables:
#   GRADLE_MAX_ATTEMPTS  total attempts (default 4)
#   GRADLE_RETRY_DELAY   seconds between attempts (default 30)
set -euo pipefail

max_attempts="${GRADLE_MAX_ATTEMPTS:-4}"
retry_delay="${GRADLE_RETRY_DELAY:-30}"
log="$(mktemp)"
trap 'rm -f "$log"' EXIT

# Matches Maven/Gradle/repository network failures only. Keep this list narrow
# so deterministic failures are not swallowed.
transient_re='Too Many Requests|status code 429|HTTP 429|Could not (download|resolve)|Could not GET|Read timed out|Connect timed out|Connection reset|UnknownHostException|Remote host terminated|repository.*timed out'

for attempt in $(seq 1 "$max_attempts"); do
  set +e
  ./gradlew "$@" 2>&1 | tee "$log"
  status=${PIPESTATUS[0]}
  set -e

  if [[ $status -eq 0 ]]; then
    exit 0
  fi

  if ! grep -qiE "$transient_re" "$log"; then
    echo "::error::Gradle failed with a non-transient error (exit $status); not retrying."
    exit "$status"
  fi

  if [[ $attempt -eq $max_attempts ]]; then
    echo "::error::Gradle still failing after $attempt attempts on transient network errors (exit $status)."
    exit "$status"
  fi

  echo "Gradle attempt $attempt failed on a transient network error; retrying in ${retry_delay}s"
  sleep "$retry_delay"
done

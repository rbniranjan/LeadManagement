#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT_DIR"

FIREBASE_PROJECT_ID="${FIREBASE_PROJECT_ID:-demo-dwps}"
EMULATOR_LOG_FILE="${EMULATOR_LOG_FILE:-/tmp/firebase_emulators_smoke.log}"
EMULATOR_PID=""

wait_for_port() {
  local port="$1"
  local timeout_seconds="${2:-45}"
  local start_time
  start_time="$(date +%s)"
  while true; do
    if command -v nc >/dev/null 2>&1; then
      if nc -z 127.0.0.1 "$port" >/dev/null 2>&1; then
        return 0
      fi
    else
      if (echo >"/dev/tcp/127.0.0.1/$port") >/dev/null 2>&1; then
        return 0
      fi
    fi

    local now
    now="$(date +%s)"
    if (( now - start_time >= timeout_seconds )); then
      return 1
    fi
    sleep 1
  done
}

cleanup() {
  if [[ -n "${EMULATOR_PID}" ]] && kill -0 "${EMULATOR_PID}" >/dev/null 2>&1; then
    kill "${EMULATOR_PID}" >/dev/null 2>&1 || true
    wait "${EMULATOR_PID}" >/dev/null 2>&1 || true
  fi
}

trap cleanup EXIT

if ! command -v firebase >/dev/null 2>&1; then
  echo "SMOKE SUMMARY: FAIL"
  echo "Reason: firebase CLI not found."
  exit 1
fi

if ! command -v adb >/dev/null 2>&1; then
  echo "SMOKE SUMMARY: FAIL"
  echo "Reason: adb not found."
  exit 1
fi

if ! adb devices | awk 'NR>1 && $2=="device"{found=1} END{exit(found?0:1)}'; then
  echo "SMOKE SUMMARY: FAIL"
  echo "Reason: no connected Android device/emulator."
  exit 1
fi

echo "Starting Firebase emulators (Auth + Firestore)..."
firebase emulators:start \
  --only auth,firestore \
  --project "${FIREBASE_PROJECT_ID}" \
  --config firebase.json \
  >"${EMULATOR_LOG_FILE}" 2>&1 &
EMULATOR_PID="$!"

if ! wait_for_port 8080 60; then
  echo "SMOKE SUMMARY: FAIL"
  echo "Reason: Firestore emulator failed to start on port 8080."
  echo "Log: ${EMULATOR_LOG_FILE}"
  exit 1
fi

if ! wait_for_port 9099 60; then
  echo "SMOKE SUMMARY: FAIL"
  echo "Reason: Auth emulator failed to start on port 9099."
  echo "Log: ${EMULATOR_LOG_FILE}"
  exit 1
fi

echo "Running instrumentation smoke tests..."
if ./gradlew connectedDebugAndroidTest -PuseFirebaseEmulator=true; then
  echo "SMOKE SUMMARY: PASS"
  exit 0
fi

echo "SMOKE SUMMARY: FAIL"
exit 1

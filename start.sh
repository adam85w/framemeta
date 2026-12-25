#!/usr/bin/env bash
# Starts framemeta in the background. The log and PID files go in this script's folder.
set -euo pipefail

DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
LOG_FILE="$DIR/framemeta.log"
PID_FILE="$DIR/framemeta.pid"


if [[ -f "$PID_FILE" ]] && kill -0 "$(cat "$PID_FILE")" 2>/dev/null; then
  echo "framemeta is already running (PID $(cat "$PID_FILE"))" >&2
  exit 1
fi

nohup java -Xmx256m -jar framemeta-0.1.0.jar >> "$LOG_FILE" 2>&1 &
echo $! > "$PID_FILE"

echo "framemeta started (PID $!), log: $LOG_FILE"

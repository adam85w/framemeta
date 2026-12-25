#!/usr/bin/env bash
# Starts framemeta in the background with a 128 MB heap.
# The log and PID files are written next to this script.

cd "$(dirname "$0")" || exit 1

nohup java -Xmx128m -jar framemeta-*.jar >> framemeta.log 2>&1 &
echo $! > framemeta.pid

echo "Started framemeta (PID $!), log: framemeta.log"

#!/usr/bin/env bash
# Keeps a copy of this project's Claude Code session logs (the build history judges may ask for),
# with Anthropic API keys redacted. Writes outside the repo; never commit the output.
# Usage: tools/logs/backup_sessions.sh [destination]   (default: ~/Documents/mission-control-session-logs)
set -euo pipefail

src="$HOME/.claude/projects/-Users-sebastienhenry-Documents-Hackathons-AI---PICO-Space-Program"
dest="${1:-$HOME/Documents/mission-control-session-logs}"

[ -d "$src" ] || { echo "No session logs at $src" >&2; exit 1; }
mkdir -p "$dest"

for f in "$src"/*.jsonl; do
  out="$dest/$(basename "$f")"
  sed -E 's/sk-ant-[A-Za-z0-9_-]{20,}/sk-ant-REDACTED/g' "$f" > "$out"
  if grep -qE 'sk-ant-[A-Za-z0-9_-]{20,}' "$out"; then
    echo "A key survived redaction in $out; not keeping it" >&2
    rm -f "$out"
    exit 1
  fi
  echo "Saved $(basename "$f") ($(du -h "$out" | cut -f1))"
done
echo "Redacted copies in $dest"

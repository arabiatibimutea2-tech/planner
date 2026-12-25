#!/usr/bin/env bash
# Puts the given files, and nothing else, on a branch of their own.
set -euo pipefail
branch=$1; shift; t=$(mktemp -d); cp "$@" "$t"/
url=$(git remote get-url origin); auth=$(git config --get-regexp 'http\..*extraheader' | head -1 | cut -d' ' -f2- || true)
cd "$t"; git init -q -b "$branch"; git add -A
git -c user.name=planner-build -c user.email=noreply@github.com commit -qm "$branch"
git -c "http.extraheader=$auth" push -qf "$url" "$branch"

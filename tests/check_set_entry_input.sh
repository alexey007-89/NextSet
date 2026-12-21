#!/bin/sh
set -eu
cd "$(dirname "$0")/.."
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
"${JAVAC:-javac}" -d "$out" app/src/main/java/app/nextset/gym/SetEntryInput.java tests/SetEntryInputTest.java
"${JAVA:-java}" -cp "$out" app.nextset.gym.SetEntryInputTest

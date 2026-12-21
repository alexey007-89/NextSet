#!/bin/sh
set -eu
cd "$(dirname "$0")/.."
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
"${JAVAC:-javac}" -d "$out" app/src/main/java/app/nextset/gym/UpdatePolicy.java tests/UpdatePolicyTest.java
"${JAVA:-java}" -cp "$out" app.nextset.gym.UpdatePolicyTest

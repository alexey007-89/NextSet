#!/bin/sh
set -eu
cd "$(dirname "$0")/.."
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
runner_java=${JAVAC:-javac}
runner_vm=${JAVA:-java}
"$runner_java" -d "$out" app/src/main/java/app/nextset/gym/MuscleGroup.java tests/MuscleGroupTest.java
python3 - "$runner_vm" "$out" <<'PY'
import re
import subprocess
import sys
from pathlib import Path
src = Path("app/src/main/java/app/nextset/gym/Catalog.java").read_text()
details = [line.split('"')[3] for line in src.splitlines()
           if line.lstrip().startswith('{"') and '"builtin:' in line]
subprocess.run([sys.argv[1], "-cp", sys.argv[2], "app.nextset.gym.MuscleGroupTest", *details], check=True)
PY

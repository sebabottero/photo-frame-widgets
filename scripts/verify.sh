#!/bin/bash
# "Done" command: tests, then the real build. Run from anywhere.
set -euo pipefail
cd "$(dirname "$0")/.."
scripts/test.sh
scripts/build.sh

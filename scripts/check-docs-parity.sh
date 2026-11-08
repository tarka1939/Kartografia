#!/usr/bin/env bash
# Fails when docs/pl and docs/en do not contain the same set of files.
set -euo pipefail
cd "$(dirname "$0")/../docs"
diff <(cd pl && find . -type f ! -name .gitkeep | sort) <(cd en && find . -type f ! -name .gitkeep | sort) \
  && echo "docs parity OK"

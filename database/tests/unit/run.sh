#!/usr/bin/env bash
set -euo pipefail

for test_file in database/tests/unit/*.sql; do
  echo "Running ${test_file}"
  psql -X -v ON_ERROR_STOP=1 -f "${test_file}"
done

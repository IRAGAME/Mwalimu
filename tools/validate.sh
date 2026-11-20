#!/usr/bin/env bash
# Valide le contenu éducatif MWALIMU hors ligne.
# Utilise tools/.venv s'il existe, sinon le python3 du système.
set -euo pipefail

cd "$(dirname "$0")/.."

PYTHON="${PYTHON:-tools/.venv/bin/python}"
if [[ ! -x "$PYTHON" ]]; then
  PYTHON="python3"
fi

"$PYTHON" tools/validate_content.py "$@"

#!/usr/bin/env bash
#
# Télécharge le GGUF Bonsai 2 2B Q2_0 utilisé par le POC local.
# Ce script de développement n'est jamais appelé par Gradle ni par l'APK.
#
# La reprise est volontairement robuste : le CDN Hugging Face coupe parfois
# une connexion après plusieurs minutes. aria2c reprend le fichier `.part`
# avec plusieurs connexions ; curl sert de repli.
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
MODEL_DIR="$ROOT/app/src/main/assets/models"
DEST="$MODEL_DIR/Ternary-Bonsai-2-2B-Q2_0.gguf"
PART="$DEST.part"
URL="${BONSAI_URL:-https://huggingface.co/prism-ml/Ternary-Bonsai-2-2B-gguf/resolve/main/Ternary-Bonsai-2-2B-Q2_0.gguf?download=true}"
EXPECTED_BYTES=546689504
# ETag LFS Hugging Face (x-linked-etag), vérifié après téléchargement.
EXPECTED_SHA256="${BONSAI_SHA256:-c2893fa6f951daee8b7263d5f49b455e57989ef56417a22125b03566dc560650}"

mkdir -p "$MODEL_DIR"

verify_sha256() {
  local file="$1"
  local actual
  actual="$(sha256sum "$file" | cut -d' ' -f1)"
  if [[ "$actual" != "$EXPECTED_SHA256" ]]; then
    echo "SHA-256 incorrect pour $file" >&2
    echo "  attendu : $EXPECTED_SHA256" >&2
    echo "  obtenu  : $actual" >&2
    return 1
  fi
  echo "SHA-256 vérifié : $actual"
}

if [[ -f "$DEST" ]]; then
  actual="$(stat -c%s "$DEST")"
  if [[ "$actual" -eq "$EXPECTED_BYTES" ]]; then
    echo "Déjà présent : $DEST ($actual octets)"
    verify_sha256 "$DEST"
    exit 0
  fi
  echo "Fichier existant de taille inattendue ($actual octets)."
  if [[ -f "$PART" ]]; then
    echo "Un fichier partiel existe déjà ; suppression du fichier complet invalide."
    rm -f "$DEST"
  else
    echo "Déplacement vers $PART pour reprendre le téléchargement."
    mv "$DEST" "$PART"
  fi
fi

if command -v aria2c >/dev/null 2>&1; then
  echo "Téléchargement avec aria2c (reprise multi-connexions)…"
  for attempt in $(seq 1 40); do
    current="$(stat -c%s "$PART" 2>/dev/null || echo 0)"
    if [[ "$current" -eq "$EXPECTED_BYTES" ]]; then
      break
    fi
    if [[ "$current" -gt "$EXPECTED_BYTES" ]]; then
      echo "Fichier partiel trop grand ($current octets)." >&2
      exit 1
    fi

    if aria2c \
      --continue=true \
      --max-connection-per-server=4 \
      --split=4 \
      --min-split-size=1M \
      --file-allocation=none \
      --timeout=30 \
      --connect-timeout=15 \
      --lowest-speed-limit=10K \
      --max-tries=0 \
      --retry-wait=5 \
      --summary-interval=0 \
      --console-log-level=warn \
      --download-result=hide \
      --auto-file-renaming=false \
      --allow-overwrite=true \
      --dir="$MODEL_DIR" \
      --out="$(basename "$PART")" \
      "$URL"; then
      break
    fi

    echo "Connexion aria2 interrompue (tentative $attempt/40) ; reprise dans 5 s…" >&2
    sleep 5
  done
else
  echo "aria2c absent ; téléchargement avec curl (reprise automatique)…"
  while true; do
    current="$(stat -c%s "$PART" 2>/dev/null || echo 0)"
    if [[ "$current" -eq "$EXPECTED_BYTES" ]]; then
      break
    fi
    if [[ "$current" -gt "$EXPECTED_BYTES" ]]; then
      echo "Fichier partiel trop grand ($current octets)." >&2
      exit 1
    fi
    if ! curl --fail --location \
      --retry 10 --retry-all-errors --retry-delay 5 \
      --speed-limit 4096 --speed-time 60 \
      --continue-at - \
      --output "$PART" \
      "$URL"; then
      echo "Connexion interrompue ; reprise dans 5 s…" >&2
      sleep 5
    fi
  done
fi

actual="$(stat -c%s "$PART" 2>/dev/null || echo 0)"
if [[ "$actual" -ne "$EXPECTED_BYTES" ]]; then
  echo "Taille incorrecte : $actual octets (attendu $EXPECTED_BYTES)." >&2
  echo "Le fichier partiel est conservé dans $PART." >&2
  exit 1
fi

verify_sha256 "$PART"
mv "$PART" "$DEST"
rm -f "$PART.aria2"
echo "Modèle installé : $DEST"
sha256sum "$DEST"

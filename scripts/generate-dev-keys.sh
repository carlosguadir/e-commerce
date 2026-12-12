#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
OUT_DIR="${1:-$ROOT_DIR/secrets/dev}"
PRIVATE_KEY="$OUT_DIR/jwt-private.pem"
PUBLIC_KEY="$OUT_DIR/jwt-public.pem"

if [[ -f "$PRIVATE_KEY" && -f "$PUBLIC_KEY" ]]; then
  echo "Dev JWT keys already exist in $OUT_DIR"
  exit 0
fi

if ! command -v openssl >/dev/null 2>&1; then
  echo "openssl is required to generate development JWT keys" >&2
  exit 1
fi

umask 077
mkdir -p "$OUT_DIR"
openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048 -out "$PRIVATE_KEY" >/dev/null 2>&1
openssl pkey -in "$PRIVATE_KEY" -pubout -out "$PUBLIC_KEY" >/dev/null 2>&1
chmod 600 "$PRIVATE_KEY"
chmod 644 "$PUBLIC_KEY"

echo "Generated development JWT keys in $OUT_DIR"
echo "These files are ignored by Git and must never be used outside local development."

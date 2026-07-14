#!/usr/bin/env bash
# Generates the RSA keypair RecordIQ uses to sign/verify license files.
#
# The PRIVATE key must be kept only by whoever is authorized to issue
# licenses (e.g. RecordIQ sales/ops) - it should never be committed to the
# application repo or shipped to a customer deployment.
#
# The PUBLIC key ships inside the backend application
# (src/main/resources/licensing/license-public.pem) so every deployment can
# verify a license file offline, without calling home.
set -euo pipefail

OUT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)/keys"
mkdir -p "$OUT_DIR"

PRIVATE_KEY="$OUT_DIR/license-private.pem"
PUBLIC_KEY="$OUT_DIR/license-public.pem"

if [[ -f "$PRIVATE_KEY" ]]; then
  echo "Keypair already exists at $OUT_DIR - refusing to overwrite. Delete it first if you really want a new one."
  exit 1
fi

openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048 -out "$PRIVATE_KEY"
openssl rsa -pubout -in "$PRIVATE_KEY" -out "$PUBLIC_KEY"

echo "Generated:"
echo "  Private key (keep secret, offline license-issuing machine only): $PRIVATE_KEY"
echo "  Public key  (ships with every RecordIQ deployment):               $PUBLIC_KEY"
echo
echo "Next step: copy the public key into the backend so it can verify licenses:"
echo "  cp $PUBLIC_KEY ../../backend/src/main/resources/licensing/license-public.pem"

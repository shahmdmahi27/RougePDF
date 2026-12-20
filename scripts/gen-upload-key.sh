#!/usr/bin/env bash
set -euo pipefail

# Local helper for generating the Google Play upload keystore.
# Run this locally on your own machine — NEVER commit the generated .jks file.

KEYSTORE_PATH="${1:-$HOME/rougepdf-upload-key.jks}"
KEY_ALIAS="${2:-rougepdf-upload}"

if [[ -f "$KEYSTORE_PATH" ]]; then
  echo "Refusing to overwrite existing keystore: $KEYSTORE_PATH" >&2
  exit 1
fi

if command -v keytool >/dev/null 2>&1; then
  KEYTOOL="$(command -v keytool)"
elif [[ -n "${JAVA_HOME:-}" && -x "$JAVA_HOME/bin/keytool" ]]; then
  KEYTOOL="$JAVA_HOME/bin/keytool"
elif [[ -x "$HOME/.jdks/temurin-17/bin/keytool" ]]; then
  KEYTOOL="$HOME/.jdks/temurin-17/bin/keytool"
else
  echo "keytool not found. Install JDK 17+ and ensure JAVA_HOME/bin is on PATH." >&2
  exit 1
fi

echo "Generating RSA 4096-bit upload keystore at: $KEYSTORE_PATH"
echo "Alias: $KEY_ALIAS"
echo "Store the keystore and passwords in an encrypted password manager."

"$KEYTOOL" -genkeypair \
  -v \
  -keystore "$KEYSTORE_PATH" \
  -alias "$KEY_ALIAS" \
  -keyalg RSA \
  -keysize 4096 \
  -validity 10000

echo ""
echo "Next steps:"
echo "1. Base64-encode for GitHub Secret KEYSTORE_BASE64:"
echo "   base64 -w 0 \"$KEYSTORE_PATH\" (Linux) or base64 -i \"$KEYSTORE_PATH\" (macOS)"
echo "2. Add KEYSTORE_BASE64, KEYSTORE_PASSWORD, KEY_ALIAS, and KEY_PASSWORD in GitHub Secrets."
echo "3. Delete any temporary clipboard or shell history copy."

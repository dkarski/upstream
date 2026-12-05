#!/usr/bin/env bash
# Once per app, before its first release: create the app's own signing key in ~/.kompakt and print what goes into
# the GitHub "release" environment. One key per app (docs/RELEASING.md "Signing keys"); never reuse another app's key.
# Every future update of the app (GitHub Releases and InkApps) must be signed with this key.
set -euo pipefail
source "$(dirname "$0")/env.sh"

KEYSTORE="$HOME/.kompakt/$APP_SLUG.jks"
ALIAS="$APP_SLUG"
if [[ -f "$KEYSTORE" ]]; then
  echo "Keystore already exists: $KEYSTORE" >&2
  exit 1
fi

read -r -s -p "Keystore password (min 6 chars): " PASS; echo
mkdir -p "$(dirname "$KEYSTORE")"
chmod 700 "$(dirname "$KEYSTORE")"
keytool -genkeypair -v -keystore "$KEYSTORE" -alias "$ALIAS" -keyalg RSA -keysize 4096 -validity 10000 \
  -storepass "$PASS" -keypass "$PASS" -dname "CN=$APP_SLUG"
chmod 600 "$KEYSTORE"

# apksigner prints the digest in lowercase hex without colons; the Release workflow compares that form.
FINGERPRINT="$(keytool -list -v -keystore "$KEYSTORE" -alias "$ALIAS" -storepass "$PASS" \
  | sed -n 's/.*SHA256: //p' | head -1 | tr -d ':' | tr 'A-F' 'a-f')"
cat <<EOF

Keystore: $KEYSTORE (alias $ALIAS, one password for the store and the key)
Release certificate SHA-256: $FINGERPRINT

Next (docs/RELEASING.md "First release setup"):
1. Back up the keystore and its password outside this computer now.
2. Put them into the GitHub "release" environment (gh asks for each password):
     base64 -i "$KEYSTORE" | gh secret set RELEASE_KEYSTORE_BASE64 --env release
     gh secret set RELEASE_STORE_PASSWORD --env release
     gh secret set RELEASE_KEY_PASSWORD --env release
     gh secret set RELEASE_KEY_ALIAS --env release --body "$ALIAS"
     gh variable set RELEASE_CERT_SHA256 --env release --body "$FINGERPRINT"
3. Publish the fingerprint in SECURITY.md.
EOF

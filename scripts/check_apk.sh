#!/usr/bin/env bash
# Checks a built APK against the release gates in spec sections 10 and 14:
#   - size is 25 MB or less
#   - permissions are exactly the allowed set
#   - no service, receiver, or wake lock declarations (battery rule)
#   - no debuggable flag
#   - optionally, the APK is signed (--require-signed)
set -euo pipefail

APK="${1:?usage: check_apk.sh <apk> [--require-signed]}"
REQUIRE_SIGNED="${2:-}"
MAX_BYTES=26214400   # 25 MiB
ALLOWED_PERMISSIONS=("android.permission.INTERNET")

BUILD_TOOLS="${ANDROID_HOME:?ANDROID_HOME must be set}/build-tools/37.0.0"
AAPT2="$BUILD_TOOLS/aapt2"

fail() { echo "::error::$1"; exit 1; }

[ -f "$APK" ] || fail "APK not found: $APK"

SIZE=$(stat -c %s "$APK")
echo "APK size: $SIZE bytes (limit $MAX_BYTES)"
[ "$SIZE" -le "$MAX_BYTES" ] || fail "APK is larger than 25 MB"

PERMS=$("$AAPT2" dump permissions "$APK" | awk '/uses-permission/ {print $2}' | tr -d "'" | sort -u)
echo "Permissions:"; echo "$PERMS" | sed 's/^/  /'
while IFS= read -r perm; do
  [ -z "$perm" ] && continue
  allowed=false
  for ok in "${ALLOWED_PERMISSIONS[@]}"; do
    [ "$perm" = "$ok" ] && allowed=true
  done
  $allowed || fail "Unexpected permission: $perm"
done <<< "$PERMS"

TREE=$("$AAPT2" dump xmltree --file AndroidManifest.xml "$APK")
if echo "$TREE" | grep -qE "E: (service|receiver)"; then
  fail "Manifest declares a service or receiver. Background work is not allowed (spec 12)."
fi
if echo "$TREE" | grep -q "android:debuggable(0x0101000f)=true"; then
  fail "Release APK is debuggable."
fi
if echo "$PERMS" | grep -q "WAKE_LOCK"; then
  fail "Wake lock permission present."
fi

if [ "$REQUIRE_SIGNED" = "--require-signed" ]; then
  "$BUILD_TOOLS/apksigner" verify "$APK" >/dev/null || fail "APK signature does not verify"
  echo "Signature: verified"
fi

echo "APK checks passed."

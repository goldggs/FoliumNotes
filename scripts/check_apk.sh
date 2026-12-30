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
# io.github.ianthella.foliumnotes.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION is declared by AndroidX core (1.17.0) for
# the app's own dynamically registered receivers. Its name is scoped to ${applicationId}, and its protectionLevel is
# "signature", so only apps signed with this app's key can hold it. Other apps cannot. Approved in D161.
# REQUEST_INSTALL_PACKAGES is required by spec 8 for the verified update install only (D94, D99).
# (The DYNAMIC permission was accepted in D32; see D134 for the exported receiver.)
ALLOWED_PERMISSIONS=(
  "android.permission.INTERNET"
  "android.permission.REQUEST_INSTALL_PACKAGES"
  "io.github.ianthella.foliumnotes.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION"
)

BUILD_TOOLS="${ANDROID_HOME:?ANDROID_HOME must be set}/build-tools/37.0.0"
AAPT2="$BUILD_TOOLS/aapt2"

fail() { echo "::error::$1"; exit 1; }

[ -f "$APK" ] || fail "APK not found: $APK"

SIZE=$(stat -c %s "$APK")
echo "APK size: $SIZE bytes (limit $MAX_BYTES)"
[ "$SIZE" -le "$MAX_BYTES" ] || fail "APK is larger than 25 MB"

PERMS=$("$AAPT2" dump permissions "$APK" | grep -o "name=[^ ]*" | sed -e "s/^name=//" -e "s/'//g" | sort -u)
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
# Components that run without the user (services, receivers) are checked by name.
# androidx.profileinstaller only receives its own system broadcast, so it is allowed.
COMPONENTS=$(python3 -c '
import re, sys
current = None
for line in sys.stdin.read().splitlines():
    match = re.search(r"E: (service|receiver|provider)\b", line)
    if match:
        current = match.group(1)
        continue
    if current and "android:name" in line:
        name = re.search(r"=\"([^\"]+)\"", line)
        print(current + " " + (name.group(1) if name else "?"))
        current = None
' <<< "$TREE")
echo "Components:"; echo "$COMPONENTS" | sed 's/^/  /'
ALLOWED_RECEIVERS=("receiver androidx.profileinstaller.ProfileInstallReceiver")
while IFS= read -r component; do
  [ -z "$component" ] && continue
  kind="${component%% *}"
  case "$kind" in
    service) fail "Manifest declares a service: $component. Background services are not allowed (spec 12)." ;;
    receiver)
      ok=false
      for allowed in "${ALLOWED_RECEIVERS[@]}"; do [ "$component" = "$allowed" ] && ok=true; done
      $ok || fail "Unexpected receiver: $component (spec 12)." ;;
  esac
done <<< "$COMPONENTS"
# Spec 11: only the launcher activity may be exported. File-open filters are not declared in v1.
EXPORTED=$(python3 -c '
import re, sys
kind = name = None
exported = {}
backup = None
# aapt2 prints a boolean either as =true / =false or as its raw value (=(type 0x12)0xffffffff / 0x0).
def is_true(line):
    value = line.rstrip()
    return value.endswith("=true") or value.endswith("0xffffffff")
def is_false(line):
    value = line.rstrip()
    return value.endswith("=false") or value.endswith(")0x0") or value.endswith("=0x0")
for line in sys.stdin.read().splitlines():
    match = re.search(r"E: (\w[\w-]*)\b", line)
    if match:
        kind, name = match.group(1), None
        continue
    if kind is None:
        continue
    if "android:name" in line and name is None:
        found = re.search(r"=\"([^\"]+)\"", line)
        name = found.group(1) if found else "?"
    if kind in ("activity", "activity-alias", "service", "receiver", "provider") and "android:exported" in line:
        exported[(kind, name)] = is_true(line)
    if kind == "application" and "android:allowBackup" in line:
        if is_false(line):
            backup = False
        elif is_true(line):
            backup = True
for (k, n), is_exported in sorted(exported.items(), key=lambda kv: str(kv[0])):
    if is_exported:
        print("exported " + k + " " + str(n))
print("allowBackup " + ("false" if backup is False else ("missing" if backup is None else "true")))
' <<< "$TREE")
echo "Exported components:"; echo "$EXPORTED" | sed 's/^/  /'
while IFS= read -r line; do
  case "$line" in
    "exported activity .MainActivity"|"exported activity io.github.ianthella.foliumnotes.MainActivity") ;;
    "allowBackup false") ;;
    "") ;;
    *) fail "Unexpected exported component or backup setting: $line (spec 11)." ;;
  esac
done <<< "$EXPORTED"
echo "$EXPORTED" | grep -q "^allowBackup false$" || fail "android:allowBackup must be false (spec 11)."

if echo "$TREE" | grep -qE "android:debuggable\(0x0101000f\)=(true|\(type 0x12\)0xffffffff)"; then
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

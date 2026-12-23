#!/usr/bin/env bash
# Verify immutable public production APK references and exact new app identity.
set -euo pipefail
tools="$ANDROID_HOME/build-tools/36.0.0"
legacy="$1"
qr="$2"
candidate="${3:-}"
printf '%s  %s\n' e6a1fc06818cd2922da617e9d9802925fd31ca2a00c96fae34fe00068e74735d "$legacy" | sha256sum -c
printf '%s  %s\n' 7a23030a6484fd13a54bfd02bce037f376b4e8be09c3722b77594e92853d1651 "$qr" | sha256sum -c
cert() {
  local data
  data=$("$tools/apksigner" verify --print-certs "$1")
  test "$(grep -cE '^Signer #[0-9]+ certificate SHA-256 digest:' <<< "$data")" = 1
  sed -n 's/^Signer #1 certificate SHA-256 digest: //p' <<< "$data"
}
legacy_cert=$(cert "$legacy")
qr_cert=$(cert "$qr")
test "$legacy_cert" = cb649f6e1c8bfdcec6bfd9d893ef2563702230101debc2afe06c2ad94ce4b88e
test "$qr_cert" = 41cfeca5c189ed0f0ecea3f90f7b012234dab2f45ddd4f7878f026061ae8f03e
test "$legacy_cert" != "$qr_cert"
export OLD_BADGING=$("$tools/aapt" dump badging "$legacy")
export QR_BADGING=$("$tools/aapt" dump badging "$qr")
if [ -n "$candidate" ]; then
  candidate_cert=$(cert "$candidate")
  test "$candidate_cert" = "$qr_cert"
  test "$candidate_cert" != "$legacy_cert"
  export NEW_BADGING=$("$tools/aapt" dump badging "$candidate")
fi
python3 - <<'PY'
import os, re
def package(name):
    value = os.environ[name]
    return re.search(r"^package: name='([^']+)' versionCode='([0-9]+)' versionName='([^']+)'", value, re.M).groups()
old_id, old_code, old_version = package("OLD_BADGING")
qr_id, _, qr_version = package("QR_BADGING")
assert old_id == "pl.termo.s040" and old_version == "0.5"
assert qr_id == "io.github.jkusa87art.qr" and qr_version == "1.1.12"
if 'NEW_BADGING' in os.environ:
    new_id, new_code, new_version = package("NEW_BADGING")
    assert new_id == "io.github.jkusa87art.termos040"
    assert new_version == "0.9.11" and int(new_code) == 18
    assert old_id != new_id
    print("New package, version and Paker production signing identity verified; legacy identity unchanged.")
else:
    print("Both independently verified production APK references match pinned identities and certificates.")
PY

#!/usr/bin/env bash
# Real emulator only: both packages must install and launch without replacing one another.
set -euo pipefail
old="pl.termo.s040"
new="io.github.jkusa87art.termos040"
legacy="$1"
candidate="$2"
tools="$ANDROID_HOME/build-tools/36.0.0"
legacy_code=$("$tools/aapt" dump badging "$legacy" | sed -nE "s/^package:.* versionCode='([0-9]+)'.*/\1/p")
candidate_code=$("$tools/aapt" dump badging "$candidate" | sed -nE "s/^package:.* versionCode='([0-9]+)'.*/\1/p")
test -n "$legacy_code"; test "$candidate_code" = "$(sed -nE "s/.*versionCode = ([0-9]+).*/\1/p" android/app/build.gradle.kts)"
# Fail rather than substitute the actual production legacy APK on an unsupported emulator ABI.
adb shell getprop ro.product.cpu.abilist
adb shell getprop ro.dalvik.vm.native.bridge
adb shell input keyevent KEYCODE_WAKEUP
adb shell wm dismiss-keyguard
adb install "$legacy"
adb install "$candidate"
adb shell pm path "$old" | grep '^package:'
adb shell pm path "$new" | grep '^package:'
# Isolated test devices have no physical camera. The legacy app requests CAMERA at
# startup even with no USB device. Grant the declared runtime permission to this
# emulator fixture only so we can actually observe both activities, without
# altering either production APK or asking the user to bypass a prompt.
adb shell pm grant "$old" android.permission.CAMERA
adb shell pm grant "$new" android.permission.CAMERA
describe() {
  adb shell dumpsys package "$1" | tr -d '\r'
}
describe "$old" > /tmp/termo-legacy.txt
describe "$new" > /tmp/termo-new.txt
python3 - "$legacy_code" "$candidate_code" <<'PY'
import sys,re
from pathlib import Path
old=Path('/tmp/termo-legacy.txt').read_text()
new=Path('/tmp/termo-new.txt').read_text()
def metadata(text):
    return [re.search(regex,text).group(1) for regex in (r'(?m)^\s*versionCode=(\d+)',r'(?m)^\s*(?:userId|appId)=(\d+)',r'(?m)^\s*dataDir=(\S+)')]
ov,ou,od=metadata(old); nv,nu,nd=metadata(new)
assert [ov,nv] == sys.argv[1:]
assert ou != nu and od != nd
assert od.endswith('/pl.termo.s040') and nd.endswith('/io.github.jkusa87art.termos040')
print('Both packages have expected versions, distinct Linux UIDs and private data directories.')
PY
launch() {
  local package="$1"
  local activity="$package/pl.termo.s040.MainActivity"
  local compact="$package/.MainActivity"
  adb shell am force-stop "$old"
  adb shell am force-stop "$new"
  adb shell am start -W -n "$package/pl.termo.s040.MainActivity" | tee /tmp/termo-launch.txt
  grep -q '^Status: ok' /tmp/termo-launch.txt
  for i in $(seq 1 60); do
    if adb shell dumpsys activity activities | grep -E 'mResumedActivity:|topResumedActivity=' | grep -F -e "$activity" -e "$compact" >/dev/null; then
      adb shell pidof "$package" | grep -E '[0-9]+'
      # Reject a crash after the first observed resumed state.
      sleep 3
      adb shell pidof "$package" | grep -E '[0-9]+'
      adb shell dumpsys activity activities | grep -E 'mResumedActivity:|topResumedActivity=' | grep -F -e "$activity" -e "$compact"
      echo "Launch and foreground verified: $package"
      return 0
    fi
    sleep 1
  done
  echo "Expected activity did not reach foreground: $package" >&2
  adb shell dumpsys activity activities | grep -E 'mResumedActivity:|topResumedActivity=' || true
  return 1
}
launch "$old"
launch "$new"
adb shell pm path "$old" | grep '^package:'
adb shell pm path "$new" | grep '^package:'
echo 'Actual legacy production APK and new candidate coexist and launch.'

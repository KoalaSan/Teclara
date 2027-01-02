#!/usr/bin/env bash
set -euo pipefail
a() { adb -s emulator-5554 "$@"; }
[[ "$(a emu avd name | head -n1 | tr -d '\r')" == teclara-signed-upgrade-ci ]]
[[ "$(a shell getprop ro.kernel.qemu | tr -d '\r')" == 1 || "$(a shell getprop ro.boot.qemu | tr -d '\r')" == 1 ]]
a shell input keyevent 82
a shell wm dismiss-keyguard || true
a install old.apk
a shell am start -W -n es.koalasan.teclara/net.matasar.keyboard.onboarding.EnableActivity
# Android's IME registry follows package installation asynchronously.
for attempt in $(seq 1 30); do
  a shell ime list -a -s | tr -d '\r' > reports/installed-imes.txt
  if grep -Fxq 'es.koalasan.teclara/net.matasar.keyboard.ime.KeyboardService' reports/installed-imes.txt; then break; fi
  sleep 1
done
cat reports/installed-imes.txt
grep -Fxq 'es.koalasan.teclara/net.matasar.keyboard.ime.KeyboardService' reports/installed-imes.txt
a shell ime enable es.koalasan.teclara/net.matasar.keyboard.ime.KeyboardService
a shell ime set es.koalasan.teclara/net.matasar.keyboard.ime.KeyboardService
a shell settings put secure show_ime_with_hard_keyboard 1
python scripts/signed-upgrade-qa-104.py seed
a install -r candidate/Teclara-v1.0.4.apk
python scripts/signed-upgrade-qa-104.py verify

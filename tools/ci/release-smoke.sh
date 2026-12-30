#!/usr/bin/env bash
# Installs the minified release APK on the running emulator, checks that it works and measures start-up.
set -euo pipefail
apk="$1"; out="$2"; mkdir -p "$out"
pkg=io.github.arturosource.esde
# When another app of the emulator hangs (often the launcher), its dialog covers ours and takes the typed text.
adb shell settings put global hide_error_dialogs 1
adb uninstall $pkg >/dev/null 2>&1 || true
adb install "$apk"
start() { adb shell am start -W -n $pkg/.MainActivity | awk -F': ' '/TotalTime/{print $2}' | tr -d '\r'; }

{
  echo "first launch (unpacks the dictionary): $(start) ms until the first frame"
  sleep 15
  adb shell pidof $pkg >/dev/null || { echo "the app crashed"; adb logcat -d -t 300; exit 1; }
  adb shell cmd package compile -m speed-profile -f $pkg >/dev/null
  times=()
  for _ in $(seq 10); do adb shell am force-stop $pkg; sleep 1; times+=("$(start)"); done
  echo "cold start, 10 runs: ${times[*]} ms, median $(printf '%s\n' "${times[@]}" | sort -n | sed -n 5p) ms"
} | tee "$out/startup.txt"

adb shell input text gegangen
found=no
for _ in $(seq 15); do
  sleep 2
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || continue
  adb pull /sdcard/ui.xml "$out/ui.xml" >/dev/null
  if grep -q "gehen" "$out/ui.xml"; then found=yes; break; fi
  # The dialog can still show up. Unless it is about our app, close it and type again; the 15 attempts are the limit.
  if grep -q 'android:id/aerr_close"' "$out/ui.xml"; then
    if grep -q 'text="Diccionario ES·DE' "$out/ui.xml"; then echo "the app hung or crashed"; break; fi
    read -r x1 y1 x2 y2 < <(grep -o 'android:id/aerr_close"[^>]*' "$out/ui.xml" | sed 's/.*bounds="//' | tr -cs '0-9' ' '; echo)
    echo "closing the dialog of another app"
    adb shell input tap $(((x1 + x2) / 2)) $(((y1 + y2) / 2))
    sleep 1
    adb shell am force-stop $pkg
    start >/dev/null
    adb shell input text gegangen
  fi
done
adb exec-out screencap -p > "$out/release.png"
[ $found = yes ] || { echo "the release build did not find 'gegangen'"; adb logcat -d -t 300; exit 1; }
echo "release build OK"

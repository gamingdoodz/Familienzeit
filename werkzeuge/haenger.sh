#!/usr/bin/env bash
# Vorübergehend: Rundgang wiederholen, bis er hängt, dann Stapelspuren ins Log.
set -u
PAKET=de.gamingdoodz.familienzeit
adb root; sleep 3; adb wait-for-device
adb install -r app/build/outputs/apk/debug/app-debug.apk >/dev/null; adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk >/dev/null
adb logcat -c; adb shell am instrument -w -r -e class $PAKET.DialogRuhe $PAKET.test/androidx.test.runner.AndroidJUnitRunner | tail -30; adb logcat -d | grep "RUHE "
ENDE=$((SECONDS + 1300))
for i in $(seq 40); do
  [ $SECONDS -gt $ENDE ] && break
  adb uninstall $PAKET >/dev/null 2>&1; adb uninstall $PAKET.test >/dev/null 2>&1
  adb install -r app/build/outputs/apk/debug/app-debug.apk >/dev/null
  adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk >/dev/null
  adb shell pm clear $PAKET >/dev/null; adb logcat -c; adb shell 'rm -f /data/anr/*'
  t=$SECONDS
  adb shell am instrument -w -r -e class $PAKET.Rundgang $PAKET.test/androidx.test.runner.AndroidJUnitRunner > /tmp/r.txt 2>&1 &
  p=$!
  while kill -0 $p 2>/dev/null; do
    sleep 1
    [ $((SECONDS - t)) -eq 31 ] && adb shell "kill -3 \$(pidof $PAKET)"
  done
  echo "Lauf $i: $((SECONDS - t)) s, $(grep -cE '^OK \(' /tmp/r.txt) OK"
  if ! grep -q "^OK (" /tmp/r.txt; then
    grep -E "shortMsg|Error" /tmp/r.txt | head -5
    adb logcat -d > /tmp/l.txt
    grep -E -A 60 "Caused by|^INSTRUMENTATION_STATUS: stack" /tmp/r.txt | head -90
    grep -q "ANR in $PAKET" /tmp/l.txt || continue
    echo "=== LOGCAT"; grep -vE "chatty|EGL_emul|gralloc" /tmp/l.txt | grep -iE "ABEND|JobService|WM-|ActivityManager|TestRunner|ActivityTaskManager|familienzeit|Choreographer" | tail -120 | cut -c1-260
    for f in $(adb shell ls /data/anr); do echo "=== SPUR $f"; adb shell cat /data/anr/$f > /tmp/s.txt; grep -n "Cmd line" /tmp/s.txt | head -3; sed -n '/^"main" /,/^$/p' /tmp/s.txt | head -70; grep -nE -A25 '^"(Instr|DefaultDispatcher|arch_disk|WM\.|androidx.work|binder:.*_[12]")' /tmp/s.txt | head -200; done
    exit 0
  fi
done
echo "Kein Hänger"

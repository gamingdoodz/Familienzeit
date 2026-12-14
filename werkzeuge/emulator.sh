#!/usr/bin/env bash
# Läuft im Workflow „Emulator“, wenn der Emulator bereit ist.
set -u
PAKET=de.gamingdoodz.familienzeit
mkdir -p ausgabe-emulator
fehler=0

absturz() { # $1 = Name, prüft das Protokoll auf Abstürze der App
  adb logcat -d > "ausgabe-emulator/$1-logcat.txt"
  if grep -E "FATAL EXCEPTION|ANR in $PAKET" -A 30 "ausgabe-emulator/$1-logcat.txt" | grep -q "$PAKET"; then
    echo "::error::$1: App abgestürzt oder hängt"
    grep -E "FATAL EXCEPTION|ANR in" -A 30 "ausgabe-emulator/$1-logcat.txt" | head -60
    fehler=1
  fi
}

zufall() { # $1 = Name
  adb logcat -c
  adb shell monkey -p $PAKET --pct-syskeys 0 --pct-appswitch 5 --throttle 120 -s 4711 -v 2500 > "ausgabe-emulator/$1-monkey.txt" 2>&1
  tail -3 "ausgabe-emulator/$1-monkey.txt"
  if grep -qE "// CRASH|// NOT RESPONDING" "ausgabe-emulator/$1-monkey.txt"; then
    echo "::error::$1: Zufallstest hat einen Absturz gefunden"
    grep -E "// CRASH|// NOT RESPONDING" -A 25 "ausgabe-emulator/$1-monkey.txt" | head -60
    fehler=1
  fi
  absturz "$1"
  adb exec-out screencap -p > "ausgabe-emulator/$1-ende.png" || true
}

# ---------- 1. Rundgang (Debug-App) ----------
adb logcat -c
geraetetest() { # $1 = Name, $2 = Testklasse, $3 = weitere Argumente
  adb shell pm clear $PAKET >/dev/null 2>&1 || true
  rm -rf app/build/outputs/androidTest-results
  if ! ./gradlew --no-daemon -PserverAdresse="$SERVER" connectedDebugAndroidTest \
      -Pandroid.testInstrumentationRunnerArguments.class="de.gamingdoodz.familienzeit.$2" $3; then
    echo "::error::$1 fehlgeschlagen"
    fehler=1
    find app/build/outputs/androidTest-results -name "*.xml" -exec grep -h -A80 "<failure" {} \; | head -150
  fi
  absturz "$1"
}
geraetetest rundgang Rundgang ""

# ---------- 1b. Jeder Knopf tut etwas (mit Familie und in der Beispielfamilie) ----------
geraetetest knoepfe KnopfPruefung ""
geraetetest knoepfe-beispiel KnopfPruefung "-Pandroid.testInstrumentationRunnerArguments.modus=beispiel"

# ---------- 1c. Echte Fingertipps auf wichtige Knöpfe (Debug-App) ----------
adb install -r app/build/outputs/apk/debug/app-debug.apk
python3 werkzeuge/knoepfe_echt.py debug || fehler=1

# ---------- 2. Zufallstest mit der Debug-App (mit Familie aus dem Rundgang? nein: frisch) ----------
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell pm clear $PAKET
adb shell pm grant $PAKET android.permission.POST_NOTIFICATIONS || true
zufall debug

# ---------- 3. Release-App (R8) mit Debug-Schlüssel signiert ----------
adb uninstall $PAKET || true
APK=$(ls app/build/outputs/apk/release/*.apk | head -1)
SIGNER=$(ls -d "$ANDROID_HOME"/build-tools/*/ | sort -V | tail -1)apksigner
"$SIGNER" sign --ks "$HOME/.android/debug.keystore" --ks-pass pass:android --key-pass pass:android --out /tmp/release.apk "$APK"
adb install /tmp/release.apk
python3 werkzeuge/knoepfe_echt.py release || fehler=1
adb shell pm grant $PAKET android.permission.POST_NOTIFICATIONS || true
adb logcat -c
adb shell am start -W -n $PAKET/.MainActivity
sleep 8
absturz release-start
zufall release

exit $fehler

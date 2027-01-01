#!/usr/bin/env bash
# Läuft im Workflow „Emulator“, wenn der Emulator bereit ist.
set -u
PAKET=de.gamingdoodz.familienzeit
mkdir -p ausgabe-emulator
fehler=0
adb reverse tcp:8399 tcp:8399 # der Test-Server ist für das Handy unter 127.0.0.1 erreichbar

absturz() { # $1 = Name, prüft das Protokoll auf Abstürze der App
  adb logcat -d > "ausgabe-emulator/$1-logcat.txt"
  # Nur unsere App zählt: Stürzt ein anderer Teil des Emulators ab (etwa die Google-Dienste), ist das kein Fehler
  if grep -qE "AndroidRuntime: Process: $PAKET|ANR in $PAKET" "ausgabe-emulator/$1-logcat.txt"; then
    echo "::error::$1: App abgestürzt oder hängt"
    grep -E "FATAL EXCEPTION|ANR in" -A 30 "ausgabe-emulator/$1-logcat.txt" | head -60
    # Bei einem Hänger: wo steht der Hauptthread, und wer hält die Sperre?
    if grep -q "ANR in $PAKET" "ausgabe-emulator/$1-logcat.txt"; then
      echo "--- Fenster und Prozesse vor dem Hänger"
      grep -m 1 -B 1500 "ANR in " "ausgabe-emulator/$1-logcat.txt" | grep -E "$PAKET|Activity(Task)?Manager|WindowManager|InputDispatcher|AndroidRuntime" | tail -80 | cut -c1-260
      adb root >/dev/null 2>&1; sleep 3; adb wait-for-device
      adb shell 'cat $(ls -t /data/anr/anr_* | head -1)' > "ausgabe-emulator/$1-anr.txt" 2>/dev/null || true
      grep -E -A 25 '^"(main|Instr|DefaultDispatcher)' "ausgabe-emulator/$1-anr.txt" | head -150
    fi
    fehler=1
  fi
}

zufall() { # $1 = Name
  adb logcat -c
  adb shell monkey -p $PAKET --pct-syskeys 0 --pct-appswitch 5 --throttle 120 -s 4711 -v 2500 > "ausgabe-emulator/$1-monkey.txt" 2>&1
  tail -3 "ausgabe-emulator/$1-monkey.txt"
  # Nur Abstürze unserer App zählen (der Launcher des Emulators stürzt beim App-Wechsel manchmal selbst ab)
  if grep -qE "// (CRASH|NOT RESPONDING): $PAKET" "ausgabe-emulator/$1-monkey.txt"; then
    echo "::error::$1: Zufallstest hat einen Absturz gefunden"
    grep -E "// CRASH|// NOT RESPONDING" -A 25 "ausgabe-emulator/$1-monkey.txt" | head -60
    echo "--- Letzte Schritte des Zufallstests davor"
    grep -B 60 -m 1 -E "// CRASH|// NOT RESPONDING" "ausgabe-emulator/$1-monkey.txt"
    fehler=1
  fi
  absturz "$1"
  adb exec-out screencap -p > "ausgabe-emulator/$1-ende.png" || true
}

# ---------- 0. Echte Fingertipps auf wichtige Knöpfe (Debug- und Release-App, schnell) ----------
adb install -r app/build/outputs/apk/debug/app-debug.apk
timeout 600 python3 werkzeuge/knoepfe_echt.py debug || fehler=1
absturz knoepfe-debug
REL=$(ls app/build/outputs/apk/release/*.apk | head -1)
SIGNER=$(ls -d "$ANDROID_HOME"/build-tools/*/ | sort -V | tail -1)apksigner
"$SIGNER" sign --ks "$HOME/.android/debug.keystore" --ks-pass pass:android --key-pass pass:android --out /tmp/release.apk "$REL"
adb uninstall $PAKET >/dev/null 2>&1 || true
adb install /tmp/release.apk
timeout 1200 python3 werkzeuge/knoepfe_echt.py release || fehler=1
absturz knoepfe-release
adb uninstall $PAKET >/dev/null 2>&1 || true
[ "${1:-}" = "schnell" ] && exit $fehler

# ---------- 1. Gerätetests (Debug-App), je Klasse frisch und mit Zeitgrenze ----------
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
geraetetest() { # $1 = Name, $2 = Testklasse, $3 = Minuten, weitere Argumente danach
  local name=$1 klasse=$2 minuten=$3; shift 3
  adb shell pm clear $PAKET >/dev/null 2>&1 || true
  adb logcat -c
  timeout $((minuten * 60)) adb shell am instrument -w -r "$@" -e class "$PAKET.$klasse" \
    $PAKET.test/androidx.test.runner.AndroidJUnitRunner > "ausgabe-emulator/$name.txt" 2>&1
  local rc=$?
  if [ $rc -ne 0 ] || ! grep -q "^OK (" "ausgabe-emulator/$name.txt"; then
    echo "::error::$name fehlgeschlagen (rc=$rc)"
    fehler=1
    grep -vE "^INSTRUMENTATION_STATUS(_CODE)?: (class|current|id|numtests|test)=" "ausgabe-emulator/$name.txt" | head -150
  fi
  absturz "$name"
}
geraetetest rundgang Rundgang 15
grep -h "ABEND " "ausgabe-emulator/rundgang-logcat.txt" | sed "s/^.*ABEND /  Abend-Hinweis: /" || true
# Termine vom Foto: echte Texterkennung mit Beispielfotos (gedruckt muss klappen, Handschrift wird gemessen)
geraetetest foto FotoErkennung 6
# Offener Dialog mit Textfeld darf nicht ständig neu zeichnen
geraetetest dialogruhe DialogRuhe 2
grep -h "RUHE " "ausgabe-emulator/dialogruhe-logcat.txt" | sed "s/^.*RUHE /  Dialog: Änderungen /" || true
# Drehen, Auf- und Zuklappen: nichts Getipptes geht verloren
geraetetest aufklappen DrehenUndAufklappen 6
grep -A 25 "KLAPPT" ausgabe-emulator/aufklappen-logcat.txt | grep -E "KLAPPT|\sat " | cut -c1-220 | head -60 || true
# Kalender zum Ausdrucken: PDFs aller Vorlagen schreiben, wieder öffnen und ansehen
geraetetest drucken DruckenAlsPdf 5
grep -h "DRUCK " "ausgabe-emulator/drucken-logcat.txt" | sed "s/^.*DRUCK /  Druck: /" || true
adb pull "/sdcard/Android/data/$PAKET/files" ausgabe-emulator/drucken >/dev/null 2>&1 || true
# Spracherkennung ohne Google: Bibliothek und Sprachpaket laufen auf diesem Android
geraetetest sprache SpracheOffline 6
# Eigener Kalender „FamilienZeit“ ohne Google-Konto im echten Android-Kalender
geraetetest handykalender HandyKalenderSpiegel 4
# Geburtstage aus echten Kontakten, ab Android 17 mit der Auswahl von Android
geraetetest kontakte KontakteAuswaehlen 4
grep -h "FOTO " "ausgabe-emulator/foto.txt" | sed 's/^.*FOTO /  /' || true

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
adb shell pm grant $PAKET android.permission.POST_NOTIFICATIONS || true
adb logcat -c
adb shell am start -W -n $PAKET/.MainActivity
sleep 8
absturz release-start
zufall release

exit $fehler

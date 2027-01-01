#!/usr/bin/env bash
# Verschließt den Sicherungsschlüssel (SCHLUESSEL) für den Code der Seite „Notfall-Kopie“ (CODE, öffentlicher RSA-Schlüssel).
#   CODE=… SCHLUESSEL=… bash werkzeuge/schluessel_verschliessen.sh empfaenger.pem ausgabe.p7m
# Ausgabe und Protokoll dürfen öffentlich sein, darum steht hier nie ein Teil des Schlüssels in einer Meldung.
set -euo pipefail
umask 077
T=$(mktemp -d); trap 'rm -rf "$T"' EXIT
fehler() { echo "::error::$1"; exit 1; }
[ -n "${SCHLUESSEL:-}" ] || fehler "Secret SICHERUNG_SCHLUESSEL fehlt."
CODE=$(printf '%s' "${CODE:-}" | tr -d ' \r\n')
[[ "$CODE" =~ ^[A-Za-z0-9+/]{500,800}=*$ ]] || fehler "Der Code ist nicht vollständig. Bitte auf der Seite „Notfall-Kopie“ noch einmal kopieren."
printf '%s' "$CODE" | base64 -d > "$T/code.der" 2>/dev/null || fehler "Der Code ist beschädigt."
openssl pkey -pubin -inform DER -in "$T/code.der" -out "$T/code.pem" 2>/dev/null || fehler "Der Code ist beschädigt."
openssl pkey -pubin -in "$T/code.pem" -noout -text | grep -q 'Public-Key: (3072 bit)' || fehler "Der Code hat die falsche Länge."
printf '%s\n' "$SCHLUESSEL" | tr -d '\r' | openssl pkey -out "$T/s.pem" 2>/dev/null || fehler "Der Sicherungsschlüssel ist nicht lesbar."
# Nur den echten herausgeben: er muss zum öffentlichen Teil im Repository passen
cmp -s <(openssl pkey -in "$T/s.pem" -pubout) <(openssl x509 -in "$1" -pubkey -noout) || fehler "Der Schlüssel passt nicht zu empfaenger.pem."
# openssl cms braucht ein Zertifikat: eines für den Code ausstellen, unterschrieben mit einem Wegwerf-Schlüssel
openssl genpkey -algorithm RSA -out "$T/w.pem" 2>/dev/null
openssl x509 -new -force_pubkey "$T/code.pem" -key "$T/w.pem" -subj "/CN=Notfall-Kopie" -days 2 -out "$T/z.pem" 2>/dev/null
openssl cms -encrypt -binary -aes256 -outform DER -in "$T/s.pem" -out "$T/aus" -recip "$T/z.pem" -keyopt rsa_padding_mode:oaep
install -m 644 "$T/aus" "$2"
echo "Schlüssel verschlossen. Nur der Browser, aus dem der Code kommt, kann ihn öffnen."

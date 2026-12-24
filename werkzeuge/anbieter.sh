#!/usr/bin/env bash
# Gibt den Namen des Anbieters (Impressum, Datenschutz) aus. Im öffentlichen Code steht er nur verschlüsselt:
# server/aussensicherung/anbieter.pem, lesbar nur mit dem Secret SICHERUNG_SCHLUESSEL (Umgebung SCHLUESSEL).
# Ändern: printf '%s\n' "<Name>" | openssl cms -encrypt -binary -aes256 -outform PEM -out server/aussensicherung/anbieter.pem \
#           -recip server/aussensicherung/empfaenger.pem -keyopt rsa_padding_mode:oaep
set -euo pipefail
cd "$(dirname "$0")/../server/aussensicherung"
umask 077
S=$(mktemp); trap 'rm -f "$S"' EXIT
printf '%s\n' "$SCHLUESSEL" > "$S"
NAME=$(openssl cms -decrypt -binary -inform PEM -inkey "$S" -in "${ANBIETER_DATEI:-anbieter.pem}")
[ -n "$NAME" ]
printf '%s\n' "$NAME"

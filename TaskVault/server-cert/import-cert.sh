#!/usr/bin/env bash
# Copiază certificatul serverului în aplicație și arată ce adrese acoperă.
#   ./import-cert.sh ../../codequest2026daemon/daemon.crt
set -euo pipefail
CRT="${1:?Folosire: $0 <cale/spre/daemon.crt>}"
DIR="$(cd "$(dirname "$0")" && pwd)"
openssl x509 -in "$CRT" -noout >/dev/null   # verifică dacă e un certificat PEM valid
cp "$CRT" "$DIR/../app/src/main/res/raw/server_cert.pem"
echo "Copiat în app/src/main/res/raw/server_cert.pem"
openssl x509 -in "$CRT" -noout -subject -enddate -ext subjectAltName
echo
echo "Verifică: IP-ul din gradle.properties (taskvault.baseUrl) trebuie să apară mai sus"
echo "și în app/src/main/res/xml/network_security_config.xml. Apoi Rebuild."

#!/usr/bin/env bash
# PENTRU COLEGUL DE BACKEND. Rulează în rădăcina repo-ului codequest2026daemon când i se schimbă IP-ul
# (DHCP la hackathon) sau când vreți să adăugați alt IP. Rezultă:
#   keystore.p12  → folosit de Spring Boot (application.yaml: key-store=file:./keystore.p12, key-alias=daemon)
#   daemon.crt    → certificatul public; se copiază în aplicația Android cu import-cert.sh
#
#   SSL_PASSWORD=... ./regen-server-cert.sh 10.41.205.42 [alt-ip ...]
set -euo pipefail
: "${SSL_PASSWORD:?Setează SSL_PASSWORD (aceeași valoare ca pentru Spring Boot)}"
[ $# -ge 1 ] || { echo "Folosire: SSL_PASSWORD=... $0 <ip-server> [alte-ip]"; exit 1; }

SAN="dns:localhost,ip:127.0.0.1,ip:10.0.2.2"
for ip in "$@"; do SAN="$SAN,ip:$ip"; done

rm -f keystore.p12 daemon.crt
keytool -genkeypair -alias daemon \
  -keyalg EC -groupname secp256r1 -sigalg SHA256withECDSA \
  -validity 365 -storetype PKCS12 -keystore keystore.p12 -storepass "$SSL_PASSWORD" \
  -dname "CN=Daemon" -ext "SAN=$SAN"
keytool -exportcert -rfc -alias daemon -keystore keystore.p12 -storepass "$SSL_PASSWORD" -file daemon.crt

echo "SAN = $SAN"
echo "Commit daemon.crt (NU keystore.p12, e în .gitignore) și repornește serverul."

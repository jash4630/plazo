#!/usr/bin/env bash
# Crea la firma de la app. Se ejecuta UNA sola vez (guía, fase 3).
set -euo pipefail
mkdir -p "$HOME/firma-plazo" && cd "$HOME/firma-plazo"
[ -f plazo.jks ] && { echo "Ya existe una firma en $PWD. No la sustituyas: perderías las actualizaciones."; exit 1; }
CLAVE=$(openssl rand -hex 24)
export CLAVE
keytool -genkeypair -keystore plazo.jks -storetype PKCS12 -alias plazo -keyalg RSA -keysize 4096 \
  -validity 10950 -dname "CN=JashFlow" -storepass:env CLAVE -keypass:env CLAVE
echo
echo "=== Secreto KEYSTORE_PASSWORD ==="
echo "$CLAVE"
echo
echo "=== Secreto KEYSTORE_BASE64 (todo el bloque, es una sola línea) ==="
base64 < plazo.jks | tr -d '\n'
echo; echo
echo "Guarda los dos valores en un gestor de contraseñas. Sin ellos no podrás actualizar la app instalada."

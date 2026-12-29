#!/usr/bin/env bash
# Cria o .env a partir do .env.example com um par de chaves JWT novo, só para uso local.
set -euo pipefail
cd "$(dirname "$0")/.."
if [ -f .env ]; then
  echo ".env já existe; nada foi alterado."
  exit 0
fi
pem="$(openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048 2>/dev/null)"
priv="$(printf '%s\n' "$pem" | openssl pkcs8 -topk8 -nocrypt -outform DER | openssl base64 -A)"
pub="$(printf '%s\n' "$pem" | openssl pkey -pubout -outform DER | openssl base64 -A)"
sed -e "s|^JWT_PRIVATE_KEY_BASE64=.*|JWT_PRIVATE_KEY_BASE64=$priv|" \
    -e "s|^JWT_PUBLIC_KEY_BASE64=.*|JWT_PUBLIC_KEY_BASE64=$pub|" .env.example > .env
echo ".env criado com chaves JWT novas."

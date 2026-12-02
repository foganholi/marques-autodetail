#!/usr/bin/env bash
set -euo pipefail
if [[ $EUID -ne 0 ]]; then
    printf 'Execute como root para instalar os serviços.\n' >&2
    exit 1
fi
cd -- "$(dirname -- "$0")"
timedatectl set-timezone America/Sao_Paulo
chmod 600 .env contas_demo.json
mkdir -p downloads backups
chmod 700 backups
export DEBIAN_FRONTEND=noninteractive
. /etc/os-release
case "$ID" in
    ubuntu|debian) ;;
    *) printf 'Sistema não preparado automaticamente: %s\n' "$ID" >&2; exit 1 ;;
esac
apt-get update
apt-get install -y ca-certificates curl python3

if ! command -v docker >/dev/null 2>&1; then
    install -m 0755 -d /etc/apt/keyrings
    curl -fsSL "https://download.docker.com/linux/$ID/gpg" -o /etc/apt/keyrings/docker.asc
    chmod a+r /etc/apt/keyrings/docker.asc
    codename="${UBUNTU_CODENAME:-$VERSION_CODENAME}"
    architecture="$(dpkg --print-architecture)"
    printf 'Types: deb\nURIs: https://download.docker.com/linux/%s\nSuites: %s\nComponents: stable\nArchitectures: %s\nSigned-By: /etc/apt/keyrings/docker.asc\n' "$ID" "$codename" "$architecture" > /etc/apt/sources.list.d/docker.sources
    apt-get update
    apt-get install -y docker-ce docker-ce-cli containerd.io docker-buildx-plugin docker-compose-plugin
fi
systemctl enable --now docker
docker compose config --quiet
docker compose up -d --build
printf 'Serviços iniciados. Aguardar HTTPS e validar a API antes de importar os dados.\n'

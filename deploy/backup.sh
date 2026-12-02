#!/usr/bin/env bash
set -euo pipefail
umask 077
cd -- "$(dirname -- "$0")"
mkdir -p backups
arquivo="backups/elite-$(date +%Y%m%d-%H%M%S).dump"
docker compose exec -T db pg_dump -U postgres -d elite_apresentacao --format=custom > "$arquivo"
docker compose exec -T db pg_restore --list < "$arquivo" > "${arquivo}.conteudo.txt"
printf 'Backup concluído: %s\n' "$arquivo"

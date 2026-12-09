#!/usr/bin/env bash
set -euo pipefail

cd /opt/wfit-internship
set -a
. deploy/.env
set +a

backup_dir=/var/backups/wfit-internship
timestamp=$(date +%Y%m%d-%H%M%S)
mkdir -p "$backup_dir"

docker compose --env-file deploy/.env -f deploy/docker-compose.server.yml -p wfit-internship exec -T mysql \
  mysqldump -u root -p"$MYSQL_ROOT_PASSWORD" --single-transaction --all-databases \
  | gzip > "$backup_dir/mysql-$timestamp.sql.gz"

tar -czf "$backup_dir/app-data-$timestamp.tar.gz" -C /var/lib/docker/volumes/wfit-internship_app-data/_data .
find "$backup_dir" -type f \( -name '*.sql.gz' -o -name '*.tar.gz' \) -mtime +14 -delete
echo "backup completed: $timestamp"
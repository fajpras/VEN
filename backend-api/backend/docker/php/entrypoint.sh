#!/bin/sh
set -eu

cd /var/www/html

# Pastikan direktori storage & cache tersedia serta dimiliki www-data
mkdir -p \
    storage/app/public \
    storage/app/private \
    storage/app/backups \
    storage/framework/cache/data \
    storage/framework/sessions \
    storage/framework/views \
    storage/logs \
    bootstrap/cache

chown www-data:www-data storage storage/app
chown -R www-data:www-data \
    storage/app/public \
    storage/app/private \
    storage/app/backups \
    storage/framework \
    storage/logs \
    bootstrap/cache

# Sinkronkan aset public/build ke volume bersama nginx jika digunakan
if [ -d /var/www/html/public ]; then
    if [ ! -L /var/www/html/public/storage ]; then
        su -s /bin/sh www-data -c "php artisan storage:link" || true
    fi
fi

# Optimasi konfigurasi, route, dan view jika .env / APP_KEY sudah tersedia
if [ -n "${APP_KEY:-}" ] || [ -f /var/www/html/.env ]; then
    su -s /bin/sh www-data -c "php artisan config:cache && php artisan route:cache && php artisan view:cache" || true
fi

exec php-fpm -F

# ==============================================================================
# Stage 1: Composer dependencies (production only)
# ==============================================================================
FROM composer:2 AS vendor
WORKDIR /app

COPY composer.json composer.lock ./
RUN composer install \
    --no-dev \
    --no-interaction \
    --prefer-dist \
    --optimize-autoloader \
    --no-scripts

# ==============================================================================
# Stage 2: Frontend assets (Vite + Tailwind CSS)
# ==============================================================================
FROM node:22-alpine AS assets
WORKDIR /app

COPY package.json package-lock.json ./
RUN npm ci --ignore-scripts

COPY resources ./resources
COPY public ./public
COPY vite.config.js ./
RUN npm run build

# ==============================================================================
# Stage 3: PHP-FPM Runtime (Hardened Production)
# ==============================================================================
FROM php:8.3-fpm-alpine AS app
WORKDIR /var/www/html

# Runtime & build dependencies
RUN apk add --no-cache \
        freetype \
        icu-libs \
        libjpeg-turbo \
        libpng \
        libwebp \
        libzip \
        mariadb-client \
        mariadb-connector-c \
        oniguruma \
    && apk add --no-cache --virtual .build-deps \
        $PHPIZE_DEPS \
        freetype-dev \
        icu-dev \
        libjpeg-turbo-dev \
        libpng-dev \
        libwebp-dev \
        libzip-dev \
        oniguruma-dev \
    && docker-php-ext-configure gd --with-freetype --with-jpeg --with-webp \
    && docker-php-ext-install -j"$(nproc)" \
        bcmath \
        gd \
        intl \
        mbstring \
        opcache \
        pcntl \
        pdo_mysql \
        zip \
    && apk del .build-deps

# Konfigurasi PHP produksi yang diperketat
COPY docker/php/99-production.ini /usr/local/etc/php/conf.d/99-production.ini

# Copy aplikasi, vendor, dan aset Vite
COPY --chown=www-data:www-data . .
COPY --from=vendor --chown=www-data:www-data /app/vendor ./vendor
COPY --from=assets --chown=www-data:www-data /app/public/build ./public/build

# Bersihkan artefak yang tidak dibutuhkan di container produksi
RUN rm -rf \
        tests \
        node_modules \
        .git \
        .env \
        .env.* \
        docker \
        docker-compose.yml \
        Dockerfile \
    && php artisan package:discover --ansi || true

# Entrypoint (konversi CRLF -> LF agar aman jika build dari Windows)
COPY docker/php/entrypoint.sh /usr/local/bin/entrypoint.sh
RUN sed -i 's/\r$//' /usr/local/bin/entrypoint.sh \
    && chmod +x /usr/local/bin/entrypoint.sh

EXPOSE 9000

HEALTHCHECK --interval=30s --timeout=5s --start-period=15s --retries=3 \
    CMD pgrep -x php-fpm >/dev/null || exit 1

ENTRYPOINT ["/usr/local/bin/entrypoint.sh"]

# ==============================================================================
# Stage 4: Nginx Web Server (Immutable Public Assets)
# ==============================================================================
FROM nginx:1.27-alpine AS nginx

COPY docker/nginx/default.conf /etc/nginx/conf.d/default.conf
COPY --from=app /var/www/html/public /var/www/html/public

EXPOSE 80

HEALTHCHECK --interval=30s --timeout=5s --start-period=10s --retries=3 \
    CMD wget -qO- http://127.0.0.1/up >/dev/null 2>&1 || exit 1

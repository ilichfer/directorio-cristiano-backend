# nginx del host para directorio.anunciaig.com → /etc/nginx/sites-available/ (enlace en sites-enabled).
# Arranca solo en HTTP; `certbot --nginx -d directorio.anunciaig.com` agrega el 443 y la redirección.

limit_req_zone $binary_remote_addr zone=directorio_api:10m rate=10r/s;

server {
    listen 80;
    listen [::]:80;
    server_name directorio.anunciaig.com;

    root  /var/www/directorio-cristiano;
    index index.html;

    client_max_body_size 2m;

    add_header X-Content-Type-Options nosniff always;
    add_header Referrer-Policy strict-origin-when-cross-origin always;

    gzip            on;
    gzip_vary       on;
    gzip_proxied    any;
    gzip_min_length 1024;
    gzip_types      text/plain text/css application/javascript application/json image/svg+xml;

    location ^~ /api/ {
        limit_req          zone=directorio_api burst=30 nodelay;
        limit_req_status   429;
        proxy_pass         http://127.0.0.1:8083;
        proxy_http_version 1.1;
        proxy_set_header   Connection        "";
        proxy_set_header   Host              $host;
        proxy_set_header   X-Real-IP         $remote_addr;
        proxy_set_header   X-Forwarded-For   $proxy_add_x_forwarded_for;
        proxy_set_header   X-Forwarded-Proto $scheme;
        proxy_read_timeout 60s;
    }

    # Assets de Vite con hash: caché larga.
    location ^~ /assets/ {
        try_files $uri =404;
        add_header Cache-Control "public, max-age=31536000, immutable" always;
        access_log off;
    }

    # index.html siempre revalidado, para que un deploy nuevo se vea al tiro.
    location = /index.html {
        add_header Cache-Control "no-cache" always;
    }

    location / {
        try_files $uri $uri/ /index.html;
    }
}

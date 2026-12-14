# Despliegue en un VPS con nginx + Docker

Instalación de prueba actual: `directorio.anunciaig.com` en el VPS compartido de anunciaig.
El VPS definitivo se arma con los mismos pasos.

En el servidor:

| Ruta | Contenido |
|---|---|
| `/opt/directorio-cristiano/docker-compose.yml` | `deploy/docker-compose.vps.yml` (Postgres + backend, puerto 8083 solo local) |
| `/opt/directorio-cristiano/app.jar` | `target/*.jar` compilado en local (el VPS no compila) |
| `/opt/directorio-cristiano/.env` | Secretos, permisos 600, generados en el servidor |
| `/opt/directorio-cristiano/scripts/limpiar-datos-demo.sql` | Script de limpieza |
| `/var/www/directorio-cristiano/` | `dist/` del front |
| `/etc/nginx/sites-available/directorio.anunciaig.com` | `deploy/nginx/directorio.anunciaig.com` |

`.env` mínimo:

```
DB_PASSWORD=<openssl rand -hex 24>
JWT_SECRET=<openssl rand -base64 48>
APP_MODERATOR_EMAILS=correo@moderador
```

## Primera instalación

```bash
mkdir -p /opt/directorio-cristiano/scripts /var/www/directorio-cristiano
# subir app.jar, docker-compose.yml, scripts/ y el dist del front; crear .env (chmod 600)
cd /opt/directorio-cristiano && docker compose up -d
ln -s /etc/nginx/sites-available/directorio.anunciaig.com /etc/nginx/sites-enabled/
nginx -t && systemctl reload nginx
# con el DNS ya apuntando al servidor:
certbot --nginx -d directorio.anunciaig.com --redirect
```

## Actualizar

- Backend: subir el nuevo `app.jar` y `docker compose up -d --force-recreate app`. Flyway migra solo.
- Front: `npm run build` y reemplazar el contenido de `/var/www/directorio-cristiano/`.

## Limpiar tiendas de ejemplo

```bash
cd /opt/directorio-cristiano
docker compose exec -T db psql -U directorio -d directorio_cristiano -v aplicar=false < scripts/limpiar-datos-demo.sql  # simulacro
docker compose exec -T db psql -U directorio -d directorio_cristiano -v aplicar=true  < scripts/limpiar-datos-demo.sql  # borra
```

## Respaldo

```bash
docker compose exec -T db pg_dump -U directorio directorio_cristiano | gzip > /opt/backups/directorio-$(date +%F).sql.gz
```

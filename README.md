# directorio-cristiano-backend

## Login con Google

Por defecto (`GOOGLE_CLIENT_ID` vacío) el endpoint `POST /api/v1/auth/google` solo acepta la
vía de demostración (`demoEmail`/`demoDisplayName`, ver `GOOGLE_DEMO_MODE`). Para activar el
login real con Google:

1. En [Google Cloud Console](https://console.cloud.google.com/), crea un proyecto (o usa uno
   existente) y configura la pantalla de consentimiento OAuth.
2. Crea una credencial **OAuth client ID** de tipo *Web application*.
3. En "Orígenes de JavaScript autorizados" agrega `http://localhost:5173` (desarrollo) y el
   dominio de producción del frontend.
4. Copia el Client ID a la variable de entorno `GOOGLE_CLIENT_ID` de este backend, y al mismo
   valor en `VITE_GOOGLE_CLIENT_ID` del frontend (`directorio-cristiano-front/.env`).
5. Reinicia ambos servicios. No se necesita client secret: se usa el flujo de ID token de
   Google Identity Services, verificado con `GoogleIdTokenVerifier`.

Detalle completo en `../specs/001-redesign-google-login/quickstart.md` y
`../specs/001-redesign-google-login/contracts/post-auth-google.md`.

## Perfiles y moderación

Detalle completo en `../specs/002-dual-profiles-approval/` (spec, contratos y quickstart).

### Perfiles

Cada cuenta empieza como **cliente** (`user_type = buyer`): explora el directorio, ve los datos
de contacto y deja testimonios. Al aceptar el acuerdo de honestidad pasa a ser también
**emprendedor** (`entrepreneur`) y puede crear negocios, sin perder lo de cliente. Aparte, una
cuenta puede tener el permiso de **moderador** (`users.is_moderator`), que da acceso a
`/api/v1/moderation/**` (`ROLE_MODERATOR`).

### Estados del negocio

| Estado | Qué significa | Visible al público |
|---|---|---|
| `draft` | Borrador; puede estar incompleto | No |
| `in_review` | Enviado; espera la decisión de un moderador | No |
| `published` | Aprobado | Sí |
| `paused` | El dueño lo ocultó; vuelve a publicarse sin revisión | No |
| `suspended` | Un moderador lo suspendió con motivo; el dueño no puede editarlo | No |

Las ediciones de un negocio publicado no tocan la ficha visible: quedan en una solicitud
pendiente (`business_change_requests`) hasta que un moderador la aprueba. Los cambios de precio
se publican al instante. Al suspender, la solicitud pendiente se cancela; al reactivar, el
negocio vuelve con su última versión aprobada y sus testimonios. Cada decisión queda en
`moderation_events`.

### Designar moderadores

Con la variable `APP_MODERATOR_EMAILS` (correos separados por coma). Las cuentas que ya existen
se marcan al arrancar el backend; las que se registren después, al crearse:

```powershell
$env:APP_MODERATOR_EMAILS="moderador@ejemplo.com,otra@ejemplo.com"
```

Alternativa por SQL, para una cuenta ya creada:

```sql
UPDATE users SET is_moderator = true WHERE email = 'moderador@ejemplo.com';
```

Un moderador no puede aprobar, rechazar, suspender ni reactivar sus propios negocios.

### Avisos al emprendedor

Al aprobar, rechazar o suspender, el dueño recibe un aviso. **Sin SMTP configurado, los avisos
solo se escriben en el log** (y el emprendedor los ve en "Mi negocio"). Para enviarlos también
por correo:

| Variable | Default | Uso |
|---|---|---|
| `MAIL_ENABLED` | `false` | `true` para enviar correos |
| `MAIL_HOST` | — | Servidor SMTP |
| `MAIL_PORT` | `587` | Puerto (STARTTLS) |
| `MAIL_USERNAME` / `MAIL_PASSWORD` | — | Credenciales SMTP |
| `MAIL_FROM` | — | Remitente; si se omite, lo pone el servidor SMTP |

Si el envío falla, se registra una advertencia y la decisión de moderación igual queda guardada.

## Despliegue

Activa el perfil de producción con `SPRING_PROFILES_ACTIVE=prod`. Ese perfil:

- exige `JWT_SECRET` (sin él el backend no arranca);
- apaga el login de demostración (`GOOGLE_DEMO_MODE`), que deja entrar con cualquier correo sin
  verificarlo, incluidos los de moderador;
- quita `/api/v1/test/**` (crea datos sin autenticación), Swagger y los actuators salvo `health`;
- deja de escribir en el log cada SQL con sus parámetros.

| Variable | Uso |
|---|---|
| `SPRING_PROFILES_ACTIVE` | `prod` |
| `JWT_SECRET` | Obligatoria; al menos 32 caracteres aleatorios |
| `DB_URL` | URL JDBC completa (p. ej. `jdbc:postgresql://host:5432/db?sslmode=require`). Si no se da, se arma con `DB_HOST`, `DB_PORT` (5432) y `DB_NAME` (`directorio_cristiano`) |
| `DB_USERNAME` / `DB_PASSWORD` | Credenciales de PostgreSQL |
| `PORT` | Puerto HTTP (8080 por defecto) |
| `APP_MODERATOR_EMAILS` | Al menos un moderador, o nadie podrá aprobar tiendas |
| `APP_CORS_ORIGINS` | Solo si el front está en otro dominio (p. ej. `https://directorio.midominio.com`); en el front, `VITE_API_URL` apunta al backend |
| `GOOGLE_CLIENT_ID` | Opcional; sin él se entra con correo y contraseña |

Flyway crea el esquema al arrancar. En una base nueva la migración V3 siembra 6 tiendas de ejemplo:
bórralas con el script de abajo antes de abrir el directorio.

## Limpiar tiendas y cuentas de ejemplo

`scripts/limpiar-datos-demo.ps1` (envoltorio de `scripts/limpiar-datos-demo.sql`) borra:

- las tiendas sin dueño (siembra de V3 y `/api/v1/test/insert-business`) y las de cuentas de ejemplo;
- las cuentas de ejemplo: login de demostración y correos `@ejemplo.com`, `@ejemplo.cl`,
  `@example.com`, `@example.cl`, junto con sus testimonios (se recalcula la nota de la tienda).

Rubros y zonas no se tocan. Una cuenta de ejemplo que moderó tiendas reales se conserva y se lista
para revisarla a mano.

```powershell
# Simulacro: muestra qué borraría y no toca nada
$env:DB_PASSWORD="..."; .\scripts\limpiar-datos-demo.ps1

# Borrar (pide escribir BORRAR)
.\scripts\limpiar-datos-demo.ps1 -Aplicar

# Contra otra base
.\scripts\limpiar-datos-demo.ps1 -DbHost mi-servidor -Puerto 5432 -BaseDatos directorio_cristiano -Usuario app -Aplicar
```

Sin PowerShell: `psql -v aplicar=true -f scripts/limpiar-datos-demo.sql` (sin `-v aplicar=true` es simulacro).

## Solicitudes de servicio y datos de contacto

Detalle completo en `../specs/003-service-requests/` (spec, contratos y quickstart).

- **Entrada**: solo correo y contraseña. `POST /auth/google` sigue existiendo, pero el front no lo
  muestra sin Client ID y el perfil `prod` rechaza el modo demo.
- **Registro**: exige teléfono/WhatsApp y zona (de la tabla `zones`); la dirección es opcional.
  Se editan con `PUT /api/v1/users/me/contact` ("Mis datos").
- **Solicitudes** (`service_requests`): un cliente pide uno o más servicios a una tienda
  publicada que no es suya. Estados `new → accepted | rejected (motivo) | cancelled` y
  `accepted → completed`, con `expectedVersion` para evitar choques (409). Una sola solicitud
  nueva por cliente y tienda (índice único parcial).
- **Privacidad**: la solicitud guarda una copia del nombre, teléfono, zona y dirección del
  cliente; solo la leen el cliente y el dueño de la tienda. La bandeja
  (`GET /businesses/{id}/service-requests`) requiere sesión aunque esté bajo `/businesses/**`.
- **Tienda suspendida**: el dueño ve sus pedidos pero no puede responderlos; pausada, sí.

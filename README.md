# Backend CAOS

Este es el backend de la tienda CAOS. Está hecho con Java 17, Spring Boot y Maven. La base del proyecto se creó con Spring Initializr.

Permite registrar usuarios, iniciar sesión, administrar productos y guardar compras y pedidos. También tiene JWT para proteger las rutas y Swagger para probarlas.

## Cómo iniciarlo

Desde PowerShell, con PostgreSQL local iniciado:

```powershell
.\iniciar-demo.ps1
```

El script conserva una clave JWT aleatoria y estable, protegida para el usuario actual, en `%LOCALAPPDATA%\CAOS`; así la demo no cierra sesiones al reiniciarse. Después abre http://localhost:8080/swagger-ui/index.html.

La terminal debe quedar abierta. Para detener el programa se usa Ctrl+C.

## CORS en producción

En el entorno donde se despliega el backend, configura `CAOS_FRONTEND_ORIGIN` con el origen exacto del frontend, sin una ruta final. Para la aplicación publicada en Vercel:

```text
CAOS_FRONTEND_ORIGIN=https://streetwear-react.vercel.app
```

Los orígenes `http://localhost:5173` y `http://127.0.0.1:5173` siguen habilitados para desarrollo local.

En Render también configura `CAOS_JWT_SECRET` con una clave aleatoria de al menos 32 bytes codificada en Base64. Mantén el mismo valor entre despliegues para que los tokens existentes sigan siendo válidos; no uses la clave de pruebas.

```text
CAOS_JWT_SECRET=<clave Base64 aleatoria de 32 bytes o más>
```

Para generar una clave en PowerShell:

```powershell
$b = New-Object byte[] 48
[Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($b)
[Convert]::ToBase64String($b)
```

El resultado mide 64 caracteres. Esa clave se guarda solo en el panel del proveedor: en `render.yaml` la variable se declara con `sync: false` y nunca se escribe en el repositorio.

## Despliegue en Render

El servicio `caos-backend` se despliega con Docker (`Dockerfile`) desde la rama `develop`, según `render.yaml`. `deploy/render` quedó como rama histórica y ya no se utiliza; si Render vuelve a esa rama se despliega una versión antigua sin refresh de tokens ni CORS de pedidos.

- URL del servicio: https://caos-backend-13ka.onrender.com
- Swagger: https://caos-backend-13ka.onrender.com/swagger-ui/index.html
- Health check: `/api/v1/products`

Variables que deben existir en el panel de Render:

| Variable | Origen |
|---|---|
| `CAOS_DB_CONNECTION` | Automática desde la base `caos-db` |
| `CAOS_DB_USER` / `CAOS_DB_PASSWORD` | Automáticas desde la base `caos-db` |
| `CAOS_JWT_SECRET` | Manual, clave Base64 privada (`sync: false`) |
| `CAOS_FRONTEND_ORIGIN` | Manual, `https://streetwear-react.vercel.app` |
| `CAOS_ADMIN_INITIAL_PASSWORD` | Opcional, para crear la cuenta de administrador |
| `CAOS_EMPLOYEE_INITIAL_PASSWORD` | Opcional, para crear la cuenta de empleado |
| `CAOS_CUSTOMER_INITIAL_PASSWORD` | Opcional, para crear la cuenta de cliente |

Sin `CAOS_JWT_SECRET` la aplicación no arranca: el `Dockerfile` exige `CAOS_DB_CONNECTION` y `SecurityConfig` exige la clave JWT. El plan gratuito suspende la instancia por inactividad, por lo que la primera petición puede tardar alrededor de un minuto.

## Cuentas para probar

En el modo demo (`.\iniciar-demo.ps1`) las tres cuentas usan la contraseña `CAOS2026!`:

- Administrador: `admin@caos.cl`. Puede crear, editar y eliminar productos.
- Empleado: `empleado@caos.cl`. Puede ver pedidos y cambiar su estado.
- Cliente: `cliente@caos.cl`. Puede comprar y consultar sus pedidos.

En producción esas cuentas se crean solo si se definen `CAOS_ADMIN_INITIAL_PASSWORD`, `CAOS_EMPLOYEE_INITIAL_PASSWORD` y `CAOS_CUSTOMER_INITIAL_PASSWORD`. Cada clave debe tener al menos 8 caracteres y no puede ser predecible (por ejemplo, `caos1234` o `admin123` se rechazan y la cuenta no se crea). Si no se definen, hay que usar el registro.

También se pueden registrar clientes con `POST /api/v1/auth/register`.

Para iniciar sesión se usa `POST /api/v1/auth/login`. La respuesta incluye un token de acceso (1 hora) y un refresh token (7 días). Cuando expire el acceso, envía el refresh token vigente a `POST /api/v1/auth/refresh`; cada refresh token se puede usar una sola vez. Para Swagger, copia el token de acceso en Authorize, sin escribir Bearer.

## Rutas principales

- `/api/v1/auth`: registro, inicio de sesión y renovación de tokens.
- `/api/v1/users/me`: consultar, actualizar o eliminar la cuenta propia.
- `/api/v1/products`: consultar productos y hacer el CRUD con el administrador.
- `/api/v1/orders`: registrar compras, consultar pedidos y actualizar estados con el empleado.
- `/api/v1/contact`: enviar mensajes de contacto y consultar la bandeja como administrador.

## Verificación del servicio publicado

Estado comprobado el 15 de diciembre de 2026 contra https://caos-backend-13ka.onrender.com:

| Petición | Resultado esperado |
|---|---|
| `GET /api/v1/products` | `200` |
| `POST /api/v1/auth/register` | `201` con el usuario creado y rol `customer` |
| `POST /api/v1/auth/login` | `200` con `token`, `refreshToken` y `role` |
| `POST /api/v1/auth/refresh` con token vigente | `200` con un par de tokens nuevo |
| `POST /api/v1/auth/refresh` con cuerpo vacío | `400` |
| `GET /api/v1/orders` con token | `200` con la lista del usuario |
| `GET /api/v1/orders` sin token | `401` |
| `OPTIONS /api/v1/orders` desde el frontend | `200` con `access-control-allow-origin`, `-methods` y `-headers` |

`/auth/refresh` aparece en `/v3/api-docs` y en Swagger.

## Datos

Los usuarios, productos, mensajes de contacto, pedidos y sus artículos se guardan en PostgreSQL mediante JPA. Flyway aplica las migraciones al iniciar; la migración V4 agrega las tablas de pedidos y refresh tokens. La base H2 se utiliza en las pruebas automatizadas.

## Pruebas

Desde la carpeta del repositorio:

```powershell
.\mvnw.cmd test
```

La suite tiene 28 pruebas: `StoreApiTests` (12), `UserApiTests` (9), `InitialAccountsTests` (4), `ContactApiTests` (2) y `StreetwearBackendApplicationTests` (1). Se ejecutan sobre H2 y no requieren PostgreSQL.


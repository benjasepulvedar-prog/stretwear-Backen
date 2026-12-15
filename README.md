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

## Cuentas para probar

Todas usan la contraseña `CAOS2026!` en el modo demo.

- Administrador: `admin@caos.cl`. Puede crear, editar y eliminar productos.
- Empleado: `empleado@caos.cl`. Puede ver pedidos y cambiar su estado.
- Cliente: `cliente@caos.cl`. Puede comprar y consultar sus pedidos.

También se pueden registrar clientes con `POST /api/v1/auth/register`.

Para iniciar sesión se usa `POST /api/v1/auth/login`. La respuesta incluye un token de acceso (1 hora) y un refresh token (7 días). Cuando expire el acceso, envía el refresh token vigente a `POST /api/v1/auth/refresh`; cada refresh token se puede usar una sola vez. Para Swagger, copia el token de acceso en Authorize, sin escribir Bearer.

## Rutas principales

- `/api/v1/auth`: registro, inicio de sesión y renovación de tokens.
- `/api/v1/users/me`: consultar, actualizar o eliminar la cuenta propia.
- `/api/v1/products`: consultar productos y hacer el CRUD con el administrador.
- `/api/v1/orders`: registrar compras, consultar pedidos y actualizar estados con el empleado.
- `/api/v1/contact`: enviar mensajes de contacto y consultar la bandeja como administrador.

## Datos

Los usuarios, productos, mensajes de contacto, pedidos y sus artículos se guardan en PostgreSQL mediante JPA. Flyway aplica las migraciones al iniciar; la migración V4 agrega las tablas de pedidos y refresh tokens. La base H2 se utiliza en las pruebas automatizadas.

## Pruebas

Desde la carpeta del repositorio:

```powershell
.\mvnw.cmd test
```


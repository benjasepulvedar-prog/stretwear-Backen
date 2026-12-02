# Backend CAOS

Este es el backend de la tienda CAOS. Está hecho con Java 17, Spring Boot y Maven. La base del proyecto se creó con Spring Initializr.

Permite registrar usuarios, iniciar sesión, administrar productos y guardar compras y pedidos. También tiene JWT para proteger las rutas y Swagger para probarlas.

## Cómo iniciarlo

Crea la base `caos` en PostgreSQL local y configura su contraseña en la terminal, en la variable
`CAOS_DB_PASSWORD`. Desde la raíz del repositorio:

```powershell
$pgPassword = Read-Host "Contraseña de PostgreSQL" -AsSecureString
$env:CAOS_DB_PASSWORD = [pscredential]::new('postgres', $pgPassword).GetNetworkCredential().Password
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=demo"
```

La URL y el usuario se pueden cambiar con `CAOS_DB_URL` y `CAOS_DB_USER`.
Si defines `CAOS_JWT_SECRET` con 32 bytes aleatorios codificados en Base64, los tokens conservan
su validez al reiniciar, hasta su vencimiento. En desarrollo, si omites la variable, JJWT
genera la clave al arrancar.

Después abre http://localhost:8080/swagger-ui/index.html.

La terminal debe quedar abierta. Para detener el programa se usa Ctrl+C.

## Cuentas para probar

Todas usan la contraseña `CAOS2026!` en el modo demo.

- Administrador: `admin@caos.cl`. Puede crear, editar y eliminar productos.
- Empleado: `empleado@caos.cl`. Puede ver pedidos y cambiar su estado.
- Cliente: `cliente@caos.cl`. Puede comprar y consultar sus pedidos.

También se pueden registrar clientes con `POST /api/v1/auth/register`.

Para iniciar sesión se usa `POST /api/v1/auth/login`. Hay que copiar el token que devuelve y pegarlo en el botón Authorize de Swagger, sin escribir Bearer.

## Rutas principales

- `/api/v1/auth`: registro e inicio de sesión.
- `/api/v1/users/me`: consultar, actualizar o eliminar la cuenta propia.
- `/api/v1/products`: consultar productos y hacer el CRUD con el administrador.
- `/api/v1/orders`: registrar compras, consultar pedidos y actualizar estados con el empleado.
- `/api/v1/contact`: enviar un mensaje o consultar la bandeja con el rol de administrador.

## Datos

PostgreSQL guarda los productos, usuarios y mensajes de contacto. Flyway crea las tablas y carga
el catálogo inicial. Los pedidos se guardan en memoria y se pierden al reiniciar el backend.
Las pruebas automáticas usan H2.

## Despliegue en Render

1. En [Render Dashboard](https://dashboard.render.com/), crea un servicio **Postgres** y un
   **Web Service** en la misma región. Conecta el repositorio del backend al Web Service,
   elige la rama que contiene el `Dockerfile` y selecciona **Docker** como runtime.
2. En **Environment** del backend, agrega las variables de la tabla. Usa los datos internos
   que muestra Render para PostgreSQL.

   | Variable | Valor |
   | --- | --- |
   | `CAOS_DB_URL` | `jdbc:postgresql://HOST_INTERNO:5432/NOMBRE_BASE` |
   | `CAOS_DB_USER` | Usuario de Render Postgres |
   | `CAOS_DB_PASSWORD` | Contraseña de Render Postgres |
   | `CAOS_JWT_SECRET` | 32 bytes aleatorios en Base64, guardados solo en el backend |
   | `CAOS_FRONTEND_ORIGIN` | URL pública del frontend, sin ruta ni barra final |

   Para generar la clave en PowerShell, ejecuta este bloque en privado y pega el resultado en Render.

   ```powershell
   $jwtBytes = New-Object byte[] 32
   $jwtRandom = [System.Security.Cryptography.RandomNumberGenerator]::Create()
   $jwtRandom.GetBytes($jwtBytes)
   $jwtRandom.Dispose()
   [Convert]::ToBase64String($jwtBytes)
   ```

3. Ajusta **Health Check Path** a `/api/v1/products` y despliega el backend. Spring Boot lee
   `PORT` de Render y aplica las migraciones al arrancar. Deja el perfil `demo` para desarrollo local.
4. Para publicar React, crea un **Static Site** desde su propio repositorio. Configura
   `SKIP_INSTALL_DEPS=true`, usa `npm ci && npm run build` como comando de compilación,
   `dist` como carpeta de publicación y la URL pública del backend como `VITE_CATALOG_API_URL`.
   En **Redirects/Rewrites**, agrega una regla **Rewrite** desde `/*` a `/index.html`.
5. Si todavía no habías agregado la URL del frontend al backend, agrega `CAOS_FRONTEND_ORIGIN`
   y vuelve a desplegar. Prueba `/api/v1/products` en la API y `/login` en React. Puedes registrar
   una cuenta de cliente desde `POST /api/v1/auth/register` en Swagger.

## Pruebas

Desde la carpeta del repositorio:

```powershell
.\mvnw.cmd test
```


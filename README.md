# Inventario Ferretería – API REST

API REST para gestionar el inventario y las ventas de una ferretería.
Curso: Desarrollo Web Integrado (100000ST62) – APF2, Semana 10.

**Tecnologías:** Java 21, Spring Boot 4.1.1, Spring Data JPA / Hibernate, Spring Security, JWT (jjwt 0.12.6), MySQL, Maven (wrapper incluido).

Otras librerías: Google Guava (validaciones), Apache Commons Lang (manejo de Strings), Apache POI (exportar a Excel) y Logback (logs en archivo).

## Requisitos

- Java 21 (`java -version`)
- MySQL en `localhost:3306`
- Postman o Thunder Client (para las pruebas)

No hace falta instalar Maven: el proyecto incluye `mvnw` / `mvnw.cmd`.

## Configuración

1. Crear la base de datos `ferreteria` y el usuario `sigef_app` (cambiar antes la clave dentro del script):

   ```bash
   mysql -u root -p < database/scripts/01_crear_base_datos.sql
   mysql -u sigef_app -p ferreteria < database/scripts/02_esquema.sql
   mysql -u sigef_app -p ferreteria < database/scripts/03_datos_iniciales.sql   # opcional: datos de ejemplo
   ```

2. La configuración vive en `application.yml` con dos perfiles: **dev** (activo por defecto) y **prod**. No hay valores sensibles en el código: las credenciales llegan solo por variables de entorno.

   | Variable | Perfil | Descripción |
   |---|---|---|
   | `DB_PASSWORD` | dev y prod, obligatoria | Contraseña de MySQL |
   | `DB_USERNAME` | opcional | Usuario de MySQL (por defecto `sigef_app`; por ejemplo `root`) |
   | `DB_HOST`, `DB_PORT`, `DB_NAME` | prod, opcionales | Ubicación de la base de datos (por defecto `localhost`, `3306`, `ferreteria`) |
   | `JWT_SECRET` | prod obligatoria, dev opcional | Clave de firma del JWT (mínimo 32 caracteres). En dev existe una clave de desarrollo |
   | `JWT_EXPIRATION_MS` | opcional | Vigencia del token en milisegundos (por defecto 1 hora) |
   | `CORS_ORIGINS` | opcional | Orígenes permitidos del frontend Angular, separados por coma (por defecto `http://localhost:4200`) |

   Windows (PowerShell):

   ```powershell
   $env:DB_USERNAME="root"
   $env:DB_PASSWORD="tu_clave_de_mysql"
   ```

   Linux / macOS:

   ```bash
   export DB_USERNAME=root
   export DB_PASSWORD="tu_clave_de_mysql"
   ```

3. En prod las tablas no se crean solas (`ddl-auto=none`): crea antes el esquema (por ejemplo, arrancando una vez con el perfil dev) y luego pasa a prod. En prod también son obligatorias `DB_USERNAME`, `DB_PASSWORD` y `JWT_SECRET`: si falta alguna, la app no arranca.

Si la base ya existía y sus tablas las creó Hibernate al arrancar la API (`ddl-auto=update`), no hace falta borrarla: `database/scripts/05_migrar_bd_existente.sql` le agrega las restricciones que faltan (ver `database/README.md`, sección 1).

## Ejecución

```bash
# Windows
.\mvnw.cmd spring-boot:run

# Linux / macOS
./mvnw spring-boot:run
```

Para correr con el perfil de producción (además de las variables de la tabla de configuración):

```powershell
$env:SPRING_PROFILES_ACTIVE="prod"
.\mvnw.cmd spring-boot:run
```

La API queda en `http://localhost:8080`. Al primer arranque se crean dos usuarios de prueba:

| Usuario | Contraseña | Rol |
|---|---|---|
| `admin` | `admin123` | ADMIN |
| `vendedor` | `vendedor123` | USER |

## Pruebas

**Automáticas (JUnit / Mockito):**

```bash
./mvnw test        # en Windows: .\mvnw.cmd test
```

**Manuales (Postman):**

1. Importar `postman/APF2_Inventario_Ferreteria_postman_collection.json`.
2. Con la app corriendo, ejecutar la colección completa (Runner) en este orden: Seguridad, CRUD y JPQL, Ventas. Los tokens y los ids se guardan solos en variables de la colección.
3. Para probar a mano: `POST /api/auth/login` y enviar el token en la cabecera `Authorization: Bearer <token>`.

## Seguridad y roles

| Ruta | Acceso |
|---|---|
| `/api/auth/**` (login, registro) | Público |
| `GET /api/**` | ADMIN y USER |
| `POST /api/ventas` | ADMIN y USER |
| `GET /api/ventas/reportes/**` | Solo ADMIN |
| `POST`, `PUT`, `DELETE` en `/api/**` (resto) | Solo ADMIN |

Sin token responde **401**; con un token de rol insuficiente responde **403**.

El frontend Angular consume la API por CORS: los orígenes permitidos se definen con `CORS_ORIGINS` (por defecto `http://localhost:4200`) y se aplican solo a `/api/**`. El registro (`POST /api/auth/register`) es público y siempre crea cuentas con rol USER.

## Documentación de la API (Swagger / OpenAPI 3)

- Swagger UI: http://localhost:8080/swagger-ui.html
- Especificación OpenAPI (JSON): http://localhost:8080/v3/api-docs

Para probar los endpoints protegidos desde Swagger:

1. Ejecutar `POST /api/auth/login` (por ejemplo `{"username": "admin", "password": "admin123"}`).
2. Copiar el valor de `token` de la respuesta.
3. Pulsar **Authorize**, pegar solo el token (sin la palabra `Bearer`) y confirmar.

Cada endpoint indica su descripción, el rol requerido, ejemplos de petición y los códigos de respuesta posibles.

## Endpoints principales

| Método | Ruta | Descripción |
|---|---|---|
| POST | `/api/auth/login` | Devuelve el JWT |
| POST | `/api/auth/register` | Registra un usuario |
| GET / POST | `/api/categorias` | Listar / crear categorías |
| GET / POST | `/api/productos` | Listar / crear productos |
| GET / PUT / DELETE | `/api/productos/{id}` | Consultar / actualizar / eliminar |
| GET | `/api/productos/paginado` | Paginación y orden |
| GET | `/api/productos/exportar` | Descarga el catálogo (productos activos) en Excel (`.xlsx`) |
| GET | `/api/productos/buscar`, `/categoria/{c}`, `/stock-bajo`, `/valor-inventario` | Consultas JPQL |
| POST | `/api/ventas` | Registra una venta (transacción: descuenta stock o revierte todo) |
| GET | `/api/ventas`, `/api/ventas/por-fechas` | Listado y filtro por fechas |
| GET | `/api/ventas/reportes/mas-vendidos`, `/reportes/por-vendedor` | Reportes JPQL (ADMIN) |

## Base de datos: respaldo, restauración e integridad

| Tarea | Windows (PowerShell) | Linux / macOS |
|---|---|---|
| Respaldo | `.\database\backup\respaldo.ps1` | `./database/backup/respaldo.sh` |
| Restauración | `.\database\backup\restaurar.ps1` | `./database/backup/restaurar.sh` |
| Verificar integridad | `cmd /c "mysql -u sigef_app -p -t ferreteria < database\scripts\04_verificar_integridad.sql"` | `mysql -u sigef_app -p -t ferreteria < database/scripts/04_verificar_integridad.sql` |

Documentación completa (tablas, columnas, relaciones, restricciones, diagrama ER y política de respaldos): [`database/README.md`](database/README.md).
## Logs

La aplicación registra su actividad con Logback en la consola y en el archivo `logs/ferreteria.log` (configuración en `src/main/resources/logback-spring.xml`). El archivo rota solo: se abre uno nuevo por día o al superar 10 MB, y se conservan 30 días como máximo. La carpeta `logs/` está en `.gitignore`.

Para cambiar la ruta del archivo, define la propiedad `logging.file.name`.

## Estructura

```
src/main/java/com/ferreteria/inventario/
  controller/   Controladores REST
  service/      Lógica de negocio y @Transactional
  repository/   Spring Data JPA y consultas JPQL (@Query)
  model/        Entidades JPA
  dto/          Objetos de petición y reporte
  security/     SecurityConfig, JwtUtil, JwtAuthFilter
  config/       CorsConfig, DataInitializer, OpenApiConfig
  exception/    GlobalExceptionHandler
postman/        Colección de pruebas
database/       Scripts SQL, respaldos y documentación de la base de datos
```

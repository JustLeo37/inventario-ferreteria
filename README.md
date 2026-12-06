# Inventario Ferretería – API REST

API REST para gestionar el inventario y las ventas de una ferretería.
Curso: Desarrollo Web Integrado (100000ST62) – APF2, Semana 10.

**Tecnologías:** Java 21, Spring Boot 4.1.1, Spring Data JPA / Hibernate, Spring Security, JWT (jjwt 0.12.6), MySQL, Maven (wrapper incluido).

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

   El detalle de cada script, el diagrama entidad-relación y el diccionario de datos están en [`database/README.md`](database/README.md).

2. Definir la clave del usuario de MySQL como variable de entorno (la lee `application.properties`; el usuario por defecto es `sigef_app` y se cambia con `DB_USERNAME`):

   - Windows (PowerShell):
     ```powershell
     $env:DB_PASSWORD="tu_clave_de_mysql"
     ```
   - Linux / macOS:
     ```bash
     export DB_PASSWORD="tu_clave_de_mysql"
     ```

3. (Opcional) Cambiar la clave de firma del JWT con la variable `JWT_SECRET` (mínimo 32 caracteres). Si no se define, se usa una clave de desarrollo. El token expira en 1 hora.

Si la base ya existía y sus tablas las creó Hibernate al arrancar la API (`ddl-auto=update`), no hace falta borrarla: `database/scripts/05_migrar_bd_existente.sql` le agrega las restricciones que faltan (ver `database/README.md`, sección 1).

## Ejecución

```bash
# Windows
.\mvnw.cmd spring-boot:run

# Linux / macOS
./mvnw spring-boot:run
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

## Estructura

```
src/main/java/com/ferreteria/inventario/
  controller/   Controladores REST
  service/      Lógica de negocio y @Transactional
  repository/   Spring Data JPA y consultas JPQL (@Query)
  model/        Entidades JPA
  dto/          Objetos de petición y reporte
  security/     SecurityConfig, JwtUtil, JwtAuthFilter
  exception/    GlobalExceptionHandler
postman/        Colección de pruebas
database/       Scripts SQL, respaldos y documentación de la base de datos
```

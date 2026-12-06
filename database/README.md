# Base de datos de SIGEF (MySQL)

Documentación de la capa de persistencia del Sistema de Gestión de Inventario para Ferretería: estructura, diccionario de datos, relaciones, restricciones, scripts, respaldo/restauración y verificación de integridad.

| Elemento | Valor |
|---|---|
| Motor | MySQL 8.0.16 o superior (InnoDB) |
| Base de datos | `ferreteria` |
| Juego de caracteres | `utf8mb4` / `utf8mb4_0900_ai_ci` |
| Usuario de la aplicación | `sigef_app` (variables `DB_USERNAME` / `DB_PASSWORD`) |
| Acceso desde Java | Spring Data JPA + Hibernate (`model/`, `repository/`) |
| Tablas | `categorias`, `productos`, `usuarios`, `ventas`, `detalle_venta` |

## Contenido de esta carpeta

```
database/
  README.md                          Esta documentación
  docs/
    diagrama-er.png / .svg           Diagrama entidad-relación
    diagrama-er.dot                  Fuente del diagrama (Graphviz)
  scripts/
    01_crear_base_datos.sql          Crea la base y el usuario sigef_app (ejecutar con root)
    02_esquema.sql                   Crea las 5 tablas con PK, UK, FK, CHECK e índices
    03_datos_iniciales.sql           Carga categorías y productos de ejemplo
    04_verificar_integridad.sql      18 controles de integridad (solo lectura)
    05_migrar_bd_existente.sql       Agrega CHECK, índices y FK a una base creada por Hibernate
  backup/
    respaldo.ps1 / respaldo.sh       Respaldo con mysqldump + huella SHA-256 + rotación
    restaurar.ps1 / restaurar.sh     Restauración + verificación de integridad
    respaldos/                       Carpeta de salida de los respaldos
```

---

## 1. Instalación de la base de datos

### Instalación nueva (recomendada)

```bash
# 1. Base y usuario (antes, cambiar la clave dentro del script)
mysql -u root -p < database/scripts/01_crear_base_datos.sql

# 2. Tablas y restricciones
mysql -u sigef_app -p ferreteria < database/scripts/02_esquema.sql

# 3. Datos de ejemplo (opcional)
mysql -u sigef_app -p ferreteria < database/scripts/03_datos_iniciales.sql

# 4. Comprobar
mysql -u sigef_app -p -t ferreteria < database/scripts/04_verificar_integridad.sql
```

En PowerShell el operador `<` no existe; usar `cmd /c "mysql -u root -p < database\scripts\01_crear_base_datos.sql"` o, dentro del cliente `mysql`, el comando `SOURCE database/scripts/01_crear_base_datos.sql;`.

Después, arrancar la API con las variables de entorno de siempre (`DB_PASSWORD`, opcionalmente `DB_USERNAME` y `JWT_SECRET`). En el primer arranque `DataInitializer` crea los usuarios `admin` y `vendedor` con su clave cifrada en BCrypt.

> Con el esquema creado por script, se recomienda que Hibernate no lo modifique. Sin tocar `application.properties`, basta con definir la variable de entorno `SPRING_JPA_HIBERNATE_DDLAUTO=none` antes de arrancar la API. Si se deja en `update`, la API funciona igual, aunque Hibernate puede agregar un índice UNIQUE duplicado con su propio nombre (`UK...`).

### Base ya creada por Hibernate

Quien ya tiene la base porque la API la creó con `ddl-auto=update` no necesita borrarla:

1. Sacar un respaldo (sección 5).
2. Ejecutar `04_verificar_integridad.sql`: todos los controles de tipo ERROR deben salir `OK`.
3. Ejecutar `05_migrar_bd_existente.sql` con `root`. Agrega las reglas `CHECK`, los índices y la FK `ventas.vendedor → usuarios.username`. Se puede volver a ejecutar sin errores.

---

## 2. Modelo entidad-relación

![Diagrama entidad-relación](docs/diagrama-er.png)

Notación pata de gallo: `||` uno y solo uno, `o|` cero o uno, `o<` cero o muchos, `|<` uno o muchos.

```mermaid
erDiagram
    CATEGORIAS |o--o{ PRODUCTOS : "clasifica"
    PRODUCTOS ||--o{ DETALLE_VENTA : "se vende en"
    VENTAS ||--|{ DETALLE_VENTA : "contiene"
    USUARIOS ||--o{ VENTAS : "registra (vendedor)"

    CATEGORIAS {
        bigint id PK
        varchar nombre UK
    }
    PRODUCTOS {
        bigint id PK
        varchar nombre
        varchar marca
        double precio
        int stock
        boolean activo
        varchar categoria
        bigint categoria_id FK
        varchar created_by
        datetime created_date
    }
    USUARIOS {
        bigint id PK
        varchar username UK
        varchar password
        varchar rol
    }
    VENTAS {
        bigint id PK
        datetime fecha
        varchar vendedor FK
        decimal total
        varchar created_by
        datetime created_date
    }
    DETALLE_VENTA {
        bigint id PK
        bigint venta_id FK
        bigint producto_id FK
        int cantidad
        decimal precio_unitario
        decimal subtotal
    }
```

### Relaciones

| Relación | Cardinalidad | Columna FK | Mapeo JPA | Al eliminar el padre |
|---|---|---|---|---|
| categorias → productos | 1 : N, opcional (un producto puede no tener categoría) | `productos.categoria_id` | `Producto.categoriaRelacionada` (`@ManyToOne`) / `Categoria.productos` (`@OneToMany`) | RESTRICT: no se puede borrar una categoría con productos |
| ventas → detalle_venta | 1 : N (una venta tiene al menos un detalle) | `detalle_venta.venta_id` | `Venta.detalles` (`@OneToMany`, `cascade = ALL`, `orphanRemoval`) / `DetalleVenta.venta` | CASCADE: los detalles se borran con su venta |
| productos → detalle_venta | 1 : N | `detalle_venta.producto_id` | `DetalleVenta.producto` (`@ManyToOne`, `optional = false`) | RESTRICT: un producto vendido no se puede borrar (por eso existe el soft delete) |
| usuarios → ventas | 1 : N | `ventas.vendedor` → `usuarios.username` | `Venta.vendedor` (texto con el usuario autenticado) | RESTRICT |

`productos` y `ventas` forman una relación muchos a muchos que se resuelve con la tabla intermedia `detalle_venta`, la cual además guarda la cantidad y el precio de ese momento.

---

## 3. Diccionario de datos

### 3.1 `categorias` (entidad `Categoria`)

Categorías del catálogo.

| Columna | Tipo | Nulo | Default | Restricciones | Descripción |
|---|---|---|---|---|---|
| `id` | BIGINT | No | AUTO_INCREMENT | PK | Identificador |
| `nombre` | VARCHAR(255) | No | | UNIQUE, CHECK no vacío | Nombre de la categoría (no se repite, sin distinguir mayúsculas ni tildes) |

### 3.2 `productos` (entidad `Producto`)

Catálogo e inventario.

| Columna | Tipo | Nulo | Default | Restricciones | Descripción |
|---|---|---|---|---|---|
| `id` | BIGINT | No | AUTO_INCREMENT | PK | Identificador |
| `nombre` | VARCHAR(255) | No | | CHECK no vacío; `@NotBlank` | Nombre del producto |
| `marca` | VARCHAR(255) | No | | CHECK no vacío; `@NotBlank` | Marca |
| `precio` | DOUBLE | No | | CHECK `>= 0`; `@PositiveOrZero` | Precio de venta actual (S/) |
| `stock` | INT | No | | CHECK `>= 0`; `@PositiveOrZero` | Unidades disponibles; la venta lo descuenta |
| `activo` | BOOLEAN | No | TRUE | | Eliminación lógica: `FALSE` = producto dado de baja |
| `categoria` | VARCHAR(255) | Sí | | | Copia del nombre de la categoría, la llena `ProductoService` |
| `categoria_id` | BIGINT | Sí | | FK → `categorias.id` | Categoría del producto |
| `created_by` | VARCHAR(50) | Sí | | No se actualiza | Auditoría: usuario que lo creó (`@CreatedBy`) |
| `created_date` | DATETIME(6) | Sí | | No se actualiza | Auditoría: fecha de creación (`@CreatedDate`) |

Índices: `idx_productos_activo_nombre (activo, nombre)` y `idx_productos_activo_stock (activo, stock)`, usados por el listado de activos, la búsqueda por nombre y el reporte de stock bajo.

### 3.3 `usuarios` (entidad `Usuario`)

Cuentas de acceso a la API.

| Columna | Tipo | Nulo | Default | Restricciones | Descripción |
|---|---|---|---|---|---|
| `id` | BIGINT | No | AUTO_INCREMENT | PK | Identificador |
| `username` | VARCHAR(50) | No | | UNIQUE | Nombre de usuario; también lo referencia `ventas.vendedor` |
| `password` | VARCHAR(255) | No | | | Hash BCrypt (empieza con `$2a$`); nunca texto plano |
| `rol` | VARCHAR(20) | No | | CHECK `IN ('ADMIN','USER')` | Rol de Spring Security |

### 3.4 `ventas` (entidad `Venta`)

Cabecera de cada venta.

| Columna | Tipo | Nulo | Default | Restricciones | Descripción |
|---|---|---|---|---|---|
| `id` | BIGINT | No | AUTO_INCREMENT | PK | Número de venta |
| `fecha` | DATETIME(6) | No | | | Fecha y hora de la venta |
| `vendedor` | VARCHAR(50) | No | | FK → `usuarios.username` | Usuario autenticado que la registró |
| `total` | DECIMAL(10,2) | No | 0.00 | CHECK `>= 0` | Suma de los subtotales de sus detalles |
| `created_by` | VARCHAR(50) | Sí | | No se actualiza | Auditoría |
| `created_date` | DATETIME(6) | Sí | | No se actualiza | Auditoría |

Índice: `idx_ventas_fecha (fecha)` para el filtro por rango de fechas y el listado ordenado.

### 3.5 `detalle_venta` (entidad `DetalleVenta`)

Productos de cada venta.

| Columna | Tipo | Nulo | Default | Restricciones | Descripción |
|---|---|---|---|---|---|
| `id` | BIGINT | No | AUTO_INCREMENT | PK | Identificador |
| `venta_id` | BIGINT | No | | FK → `ventas.id` (CASCADE) | Venta a la que pertenece |
| `producto_id` | BIGINT | No | | FK → `productos.id` (RESTRICT) | Producto vendido |
| `cantidad` | INT | No | | CHECK `>= 1` | Unidades vendidas |
| `precio_unitario` | DECIMAL(10,2) | No | | CHECK `>= 0` | Precio del producto al momento de la venta |
| `subtotal` | DECIMAL(10,2) | No | | CHECK `= precio_unitario * cantidad` | Importe de la línea |

---

## 4. Restricciones e integridad

### 4.1 Resumen de restricciones

| Tipo | Nombre | Tabla | Regla |
|---|---|---|---|
| PRIMARY KEY | `pk_*` | todas | `id` autoincremental |
| UNIQUE | `uk_categorias_nombre` | categorias | nombre único |
| UNIQUE | `uk_usuarios_username` | usuarios | username único |
| FOREIGN KEY | `fk_productos_categoria` | productos | `categoria_id` → `categorias.id`, ON DELETE RESTRICT |
| FOREIGN KEY | `fk_ventas_vendedor` | ventas | `vendedor` → `usuarios.username`, ON DELETE RESTRICT, ON UPDATE CASCADE |
| FOREIGN KEY | `fk_detalle_venta_venta` | detalle_venta | `venta_id` → `ventas.id`, ON DELETE CASCADE |
| FOREIGN KEY | `fk_detalle_venta_producto` | detalle_venta | `producto_id` → `productos.id`, ON DELETE RESTRICT |
| CHECK | `ck_productos_precio`, `ck_productos_stock` | productos | precio y stock no negativos |
| CHECK | `ck_productos_nombre`, `ck_productos_marca`, `ck_categorias_nombre` | productos, categorias | texto no vacío |
| CHECK | `ck_usuarios_rol` | usuarios | rol ADMIN o USER |
| CHECK | `ck_ventas_total` | ventas | total no negativo |
| CHECK | `ck_detalle_cantidad`, `ck_detalle_precio`, `ck_detalle_subtotal` | detalle_venta | cantidad ≥ 1, precio ≥ 0, subtotal = precio × cantidad |

### 4.2 Cómo se protege la integridad en cada capa

| Regla de negocio | Base de datos | Aplicación |
|---|---|---|
| No vender más de lo que hay en stock | CHECK `stock >= 0` | `VentaService` valida el stock y bloquea la fila (`PESSIMISTIC_WRITE`) |
| Una venta se guarda completa o no se guarda | Transacción InnoDB | `@Transactional` en `registrarVenta` |
| No perder el historial de ventas | FK RESTRICT en `producto_id` | Soft delete: `DELETE` solo pone `activo = FALSE` |
| Precio histórico de cada venta | `precio_unitario` en `detalle_venta` | Se copia del producto al vender |
| Total de la venta coherente | CHECK del subtotal | `DetalleVenta` calcula el subtotal y `VentaService` suma el total |
| Datos de entrada válidos | CHECK y NOT NULL | Bean Validation (`@NotBlank`, `@NotNull`, `@PositiveOrZero`) |
| Trazabilidad | `created_by`, `created_date` | Auditoría JPA (`@EnableJpaAuditing`, `AuditorAware`) |

### 4.3 Verificación de integridad

`scripts/04_verificar_integridad.sql` ejecuta 18 controles y devuelve un resumen con resultado `OK`, `ERROR` o `ADVERTENCIA`, el detalle de los registros con problemas, las restricciones declaradas (desde `information_schema`) y un conteo por tabla.

| N.° | Control | Tipo |
|---|---|---|
| 01 | Productos con `categoria_id` inexistente | ERROR |
| 02 | Texto `categoria` distinto del nombre de la categoría relacionada | ERROR |
| 03 | Productos sin categoría | ADVERTENCIA |
| 04 | Precio o stock negativo o nulo | ERROR |
| 05 | Nombre o marca vacíos | ERROR |
| 06 | Productos activos duplicados (nombre + marca) | ADVERTENCIA |
| 07 | Detalles cuya venta no existe | ERROR |
| 08 | Detalles cuyo producto no existe | ERROR |
| 09 | Cantidad < 1 o precio negativo | ERROR |
| 10 | Subtotal ≠ precio unitario × cantidad | ERROR |
| 11 | Ventas sin detalles | ERROR |
| 12 | Total de la venta ≠ suma de subtotales | ERROR |
| 13 | Vendedor que no existe en `usuarios` | ERROR |
| 14 | Ventas con fecha futura | ERROR |
| 15 | Rol distinto de ADMIN/USER | ERROR |
| 16 | Claves sin cifrar (no BCrypt) | ERROR |
| 17 | Productos o ventas sin auditoría (creados antes de activarla) | ADVERTENCIA |
| 18 | Productos inactivos con ventas (historial conservado: es lo esperado) | ADVERTENCIA |

**Prueba recomendada para la evidencia:** registrar dos o tres ventas por la API (Postman o Swagger), dar de baja un producto vendido con `DELETE /api/productos/{id}` y ejecutar el script. Los controles ERROR deben salir `OK` y el 18 debe mostrar el producto inactivo con historial.

---

## 5. Respaldo y restauración

### 5.1 Respaldo

Windows (PowerShell, desde la raíz del proyecto):

```powershell
$env:DB_PASSWORD = "tu_clave"
.\database\backup\respaldo.ps1
# Opciones: -Usuario root  -Conservar 10  -MysqlBin "C:\Program Files\MySQL\MySQL Server 8.0\bin"
```

Linux / macOS:

```bash
export DB_PASSWORD="tu_clave"
./database/backup/respaldo.sh          # CONSERVAR=10 ./database/backup/respaldo.sh
```

Qué hace:

1. Ejecuta `mysqldump --single-transaction`, que toma una copia consistente sin detener la API.
2. Guarda `database/backup/respaldos/sigef_ferreteria_AAAAMMDD_HHMMSS.sql` con la estructura, los datos y `CREATE DATABASE IF NOT EXISTS`.
3. Comprueba que el archivo termine en `-- Dump completed` (respaldo completo).
4. Genera la huella `*.sql.sha256` para detectar archivos dañados o alterados.
5. Conserva los 7 respaldos más recientes y borra los anteriores.

La clave no se escribe en la línea de comandos: se pasa a `mysqldump` en un archivo temporal que se elimina al terminar.

Si PowerShell bloquea el script, habilitar la ejecución solo para la sesión actual: `Set-ExecutionPolicy -Scope Process Bypass`.

### 5.2 Restauración

Detener la API antes de restaurar.

```powershell
.\database\backup\restaurar.ps1                       # el respaldo más reciente
.\database\backup\restaurar.ps1 -Archivo .\database\backup\respaldos\sigef_ferreteria_20261205_190000.sql
```

```bash
./database/backup/restaurar.sh                        # el más reciente
./database/backup/restaurar.sh database/backup/respaldos/sigef_ferreteria_20261205_190000.sql
```

Qué hace:

1. Verifica la huella SHA-256 y se detiene si no coincide.
2. Pide escribir `SI` para confirmar, porque reemplaza las tablas actuales (`-Forzar` o `FORZAR=1` omite la pregunta).
3. Carga el respaldo con el cliente `mysql` y se detiene en el primer error.
4. Ejecuta `04_verificar_integridad.sql` y muestra el resumen.

### 5.3 Política sugerida

| Aspecto | Recomendación |
|---|---|
| Frecuencia | Diaria (Programador de tareas de Windows o `cron`) y antes de cada despliegue o migración |
| Retención | 7 respaldos diarios en el equipo (`-Conservar` / `CONSERVAR`) |
| Copia externa | Copiar el respaldo y su `.sha256` a otro medio (nube o disco externo) |
| Prueba | Restaurar en una base de prueba al menos una vez por sprint y revisar el resumen de integridad |
| Repositorio | Los respaldos no se suben a GitHub (`.gitignore`), salvo el de entrega final en `respaldos/entrega/` |

Tarea programada en Windows (diaria a las 23:00):

```powershell
schtasks /Create /SC DAILY /ST 23:00 /TN "SIGEF respaldo" /TR "powershell -ExecutionPolicy Bypass -File C:\ruta\inventario-ferreteria\database\backup\respaldo.ps1"
```

En una tarea programada no hay quien escriba la clave: definir `DB_PASSWORD` como variable de entorno del usuario de Windows que ejecuta la tarea.

---

## 6. Correspondencia entidad JPA ↔ tabla

| Entidad (`model/`) | Tabla | Repositorio | Consultas propias |
|---|---|---|---|
| `Categoria` | `categorias` | `CategoriaRepository` | CRUD de Spring Data |
| `Producto` | `productos` | `ProductoRepository` | `findByActivoTrue`, `buscarPorNombre`, `buscarPorNombreCategoria`, `buscarStockBajo`, `calcularValorInventario`, `buscarParaActualizar` (bloqueo pesimista) |
| `Usuario` | `usuarios` | `UsuarioRepository` | `findByUsername`, `existsByUsername` |
| `Venta` | `ventas` | `VentaRepository` | `buscarPorRangoFechas`, `productosMasVendidos`, `totalPorVendedor` |
| `DetalleVenta` | `detalle_venta` | (se guarda en cascada con `Venta`) | |

Hibernate convierte los nombres de atributo a columnas en snake_case (`precioUnitario` → `precio_unitario`).

---

## 7. Observaciones y mejoras propuestas

Puntos detectados al revisar el modelo. No se cambiaron en esta rama para no afectar el código de los demás módulos; quedan como recomendación.

1. **`productos.precio` es `DOUBLE`** y `ventas.total` es `DECIMAL(10,2)`. Para dinero conviene `DECIMAL`: pasar `Producto.precio` a `BigDecimal` con `@Column(precision = 10, scale = 2)` y actualizar los tests.
2. **`productos.categoria` duplica el nombre** que ya está en `categorias`. Hoy `ProductoService` lo mantiene sincronizado y el control 02 lo verifica; a futuro se puede eliminar la columna y obtener el nombre por la relación.
3. **`ventas.vendedor` guarda el username y no el `id`**. Esta rama agrega la FK a `usuarios.username` para garantizar que el vendedor exista; lo ideal sería una relación `@ManyToOne Usuario`.
4. **`ddl-auto=update`** es útil en desarrollo, pero en producción el esquema debe venir de los scripts versionados: usar `validate` o `none` en el perfil de producción y retirar a `sigef_app` los privilegios `CREATE`, `ALTER`, `DROP` e `INDEX` cuando ya no los necesite Hibernate (los respaldos siguen funcionando sin ellos; la restauración se hace con `root`).

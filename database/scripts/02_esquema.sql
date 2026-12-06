-- =====================================================================
-- SIGEF - Script 02: esquema de la base de datos 'ferreteria'
-- ---------------------------------------------------------------------
-- Crea las 5 tablas que usan las entidades JPA del proyecto:
--   categorias, productos, usuarios, ventas, detalle_venta
--
-- Los nombres y tipos de columna coinciden con el mapeo de Hibernate
-- (model/*.java), por lo que la API funciona igual sobre este esquema.
-- Ademas agrega restricciones que la base debe garantizar aunque alguien
-- inserte datos fuera de la API: CHECK, claves foraneas con accion
-- definida e indices para las consultas JPQL.
--
-- Ejecutar sobre una base vacia (instalacion nueva):
--   mysql -u sigef_app -p ferreteria < database/scripts/02_esquema.sql
-- Para una base que ya creo Hibernate, usar 05_migrar_bd_existente.sql.
-- =====================================================================

USE ferreteria;

-- ---------------------------------------------------------------------
-- 1. categorias  (entidad Categoria)
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS categorias (
    id      BIGINT       NOT NULL AUTO_INCREMENT,
    nombre  VARCHAR(255) NOT NULL,
    CONSTRAINT pk_categorias        PRIMARY KEY (id),
    CONSTRAINT uk_categorias_nombre UNIQUE (nombre),
    CONSTRAINT ck_categorias_nombre CHECK (CHAR_LENGTH(TRIM(nombre)) > 0)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = 'Categorias del catalogo (Herramientas, Electricidad, ...)';

-- ---------------------------------------------------------------------
-- 2. usuarios  (entidad Usuario)
--    Se crea antes que ventas porque ventas.vendedor la referencia.
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS usuarios (
    id        BIGINT       NOT NULL AUTO_INCREMENT,
    username  VARCHAR(50)  NOT NULL,
    password  VARCHAR(255) NOT NULL COMMENT 'Hash BCrypt, nunca texto plano',
    rol       VARCHAR(20)  NOT NULL COMMENT 'ADMIN o USER',
    CONSTRAINT pk_usuarios          PRIMARY KEY (id),
    CONSTRAINT uk_usuarios_username UNIQUE (username),
    CONSTRAINT ck_usuarios_rol      CHECK (rol IN ('ADMIN', 'USER'))
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = 'Usuarios de la API (autenticacion JWT)';

-- ---------------------------------------------------------------------
-- 3. productos  (entidad Producto)
--    - activo: eliminacion logica (soft delete). DELETE /api/productos/{id}
--      pone activo = FALSE; la fila nunca se borra.
--    - categoria: copia del nombre de la categoria (la llena
--      ProductoService). La relacion real es categoria_id.
--    - created_by / created_date: auditoria JPA (@CreatedBy, @CreatedDate).
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS productos (
    id            BIGINT       NOT NULL AUTO_INCREMENT,
    nombre        VARCHAR(255) NOT NULL,
    marca         VARCHAR(255) NOT NULL,
    precio        DOUBLE       NOT NULL,
    stock         INT          NOT NULL,
    activo        BOOLEAN      NOT NULL DEFAULT TRUE,
    categoria     VARCHAR(255) NULL,
    categoria_id  BIGINT       NULL,
    created_by    VARCHAR(50)  NULL,
    created_date  DATETIME(6)  NULL,
    CONSTRAINT pk_productos           PRIMARY KEY (id),
    CONSTRAINT fk_productos_categoria FOREIGN KEY (categoria_id)
        REFERENCES categorias (id)
        ON UPDATE CASCADE
        ON DELETE RESTRICT,
    CONSTRAINT ck_productos_precio    CHECK (precio >= 0),
    CONSTRAINT ck_productos_stock     CHECK (stock >= 0),
    CONSTRAINT ck_productos_nombre    CHECK (CHAR_LENGTH(TRIM(nombre)) > 0),
    CONSTRAINT ck_productos_marca     CHECK (CHAR_LENGTH(TRIM(marca)) > 0),
    -- Consultas JPQL: findByActivoTrue, buscarPorNombre, buscarStockBajo
    INDEX idx_productos_activo_nombre (activo, nombre),
    INDEX idx_productos_activo_stock  (activo, stock)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = 'Catalogo de productos e inventario (stock)';

-- ---------------------------------------------------------------------
-- 4. ventas  (entidad Venta) - cabecera de la venta
--    vendedor = username del usuario autenticado que registro la venta.
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS ventas (
    id            BIGINT         NOT NULL AUTO_INCREMENT,
    fecha         DATETIME(6)    NOT NULL,
    vendedor      VARCHAR(50)    NOT NULL,
    total         DECIMAL(10, 2) NOT NULL DEFAULT 0.00,
    created_by    VARCHAR(50)    NULL,
    created_date  DATETIME(6)    NULL,
    CONSTRAINT pk_ventas          PRIMARY KEY (id),
    CONSTRAINT fk_ventas_vendedor FOREIGN KEY (vendedor)
        REFERENCES usuarios (username)
        ON UPDATE CASCADE
        ON DELETE RESTRICT,
    CONSTRAINT ck_ventas_total    CHECK (total >= 0),
    -- Consulta JPQL buscarPorRangoFechas y listado ordenado por fecha
    INDEX idx_ventas_fecha (fecha)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = 'Cabecera de cada venta registrada';

-- ---------------------------------------------------------------------
-- 5. detalle_venta  (entidad DetalleVenta) - lineas de cada venta
--    precio_unitario guarda el precio del momento de la venta, asi el
--    historico no cambia si despues se modifica el precio del producto.
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS detalle_venta (
    id               BIGINT         NOT NULL AUTO_INCREMENT,
    venta_id         BIGINT         NOT NULL,
    producto_id      BIGINT         NOT NULL,
    cantidad         INT            NOT NULL,
    precio_unitario  DECIMAL(10, 2) NOT NULL,
    subtotal         DECIMAL(10, 2) NOT NULL,
    CONSTRAINT pk_detalle_venta          PRIMARY KEY (id),
    CONSTRAINT fk_detalle_venta_venta    FOREIGN KEY (venta_id)
        REFERENCES ventas (id)
        ON UPDATE CASCADE
        ON DELETE CASCADE,
    CONSTRAINT fk_detalle_venta_producto FOREIGN KEY (producto_id)
        REFERENCES productos (id)
        ON UPDATE CASCADE
        ON DELETE RESTRICT,
    CONSTRAINT ck_detalle_cantidad       CHECK (cantidad >= 1),
    CONSTRAINT ck_detalle_precio         CHECK (precio_unitario >= 0),
    CONSTRAINT ck_detalle_subtotal       CHECK (subtotal = precio_unitario * cantidad)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = 'Lineas (productos) de cada venta';

-- Las FK venta_id y producto_id ya crean su indice automaticamente (InnoDB).

-- Comprobacion
SHOW TABLES;

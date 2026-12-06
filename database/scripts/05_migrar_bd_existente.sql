-- =====================================================================
-- SIGEF - Script 05: completar una base creada por Hibernate
-- ---------------------------------------------------------------------
-- Si la base 'ferreteria' se creo arrancando la API (ddl-auto=update),
-- ya tiene tablas, claves primarias, UNIQUE y FK, pero le faltan las
-- reglas CHECK, los indices de consulta y la FK de ventas.vendedor que
-- define 02_esquema.sql. Este script las agrega sin borrar datos.
--
-- Pasos:
--   1. Sacar un respaldo (database/backup/respaldo.ps1 o respaldo.sh).
--   2. Ejecutar 04_verificar_integridad.sql: todos los controles de tipo
--      ERROR deben salir OK; si no, MySQL rechazara las restricciones.
--   3. Ejecutarlo con root (crea un procedimiento temporal, para lo cual
--      sigef_app no tiene permiso):
--      mysql -u root -p ferreteria < database/scripts/05_migrar_bd_existente.sql
--
-- Se puede ejecutar mas de una vez: cada restriccion o indice se crea
-- solo si todavia no existe.
-- =====================================================================

USE ferreteria;

DROP PROCEDURE IF EXISTS sigef_agregar_si_no_existe;

DELIMITER //
-- Ejecuta 'sentencia' solo si en 'tabla' no existe una restriccion o
-- indice llamado 'nombre'.
CREATE PROCEDURE sigef_agregar_si_no_existe(
    IN tabla     VARCHAR(64),
    IN nombre    VARCHAR(64),
    IN sentencia TEXT)
BEGIN
    DECLARE existe INT DEFAULT 0;

    SELECT COUNT(*) INTO existe FROM (
        SELECT CONSTRAINT_NAME AS n FROM information_schema.TABLE_CONSTRAINTS
         WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = tabla
           AND CONSTRAINT_NAME = nombre
        UNION ALL
        SELECT INDEX_NAME FROM information_schema.STATISTICS
         WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = tabla
           AND INDEX_NAME = nombre
    ) AS t;

    IF existe = 0 THEN
        SET @sql_sigef = sentencia;
        PREPARE stmt FROM @sql_sigef;
        EXECUTE stmt;
        DEALLOCATE PREPARE stmt;
        SELECT CONCAT('Agregado: ', tabla, '.', nombre) AS resultado;
    ELSE
        SELECT CONCAT('Ya existia: ', tabla, '.', nombre) AS resultado;
    END IF;
END //
DELIMITER ;

-- categorias
CALL sigef_agregar_si_no_existe('categorias', 'ck_categorias_nombre',
  'ALTER TABLE categorias ADD CONSTRAINT ck_categorias_nombre CHECK (CHAR_LENGTH(TRIM(nombre)) > 0)');

-- usuarios
CALL sigef_agregar_si_no_existe('usuarios', 'ck_usuarios_rol',
  'ALTER TABLE usuarios ADD CONSTRAINT ck_usuarios_rol CHECK (rol IN (''ADMIN'', ''USER''))');

-- productos
CALL sigef_agregar_si_no_existe('productos', 'ck_productos_precio',
  'ALTER TABLE productos ADD CONSTRAINT ck_productos_precio CHECK (precio >= 0)');
CALL sigef_agregar_si_no_existe('productos', 'ck_productos_stock',
  'ALTER TABLE productos ADD CONSTRAINT ck_productos_stock CHECK (stock >= 0)');
CALL sigef_agregar_si_no_existe('productos', 'ck_productos_nombre',
  'ALTER TABLE productos ADD CONSTRAINT ck_productos_nombre CHECK (CHAR_LENGTH(TRIM(nombre)) > 0)');
CALL sigef_agregar_si_no_existe('productos', 'ck_productos_marca',
  'ALTER TABLE productos ADD CONSTRAINT ck_productos_marca CHECK (CHAR_LENGTH(TRIM(marca)) > 0)');
CALL sigef_agregar_si_no_existe('productos', 'idx_productos_activo_nombre',
  'CREATE INDEX idx_productos_activo_nombre ON productos (activo, nombre)');
CALL sigef_agregar_si_no_existe('productos', 'idx_productos_activo_stock',
  'CREATE INDEX idx_productos_activo_stock ON productos (activo, stock)');

-- ventas
CALL sigef_agregar_si_no_existe('ventas', 'ck_ventas_total',
  'ALTER TABLE ventas ADD CONSTRAINT ck_ventas_total CHECK (total >= 0)');
CALL sigef_agregar_si_no_existe('ventas', 'idx_ventas_fecha',
  'CREATE INDEX idx_ventas_fecha ON ventas (fecha)');
CALL sigef_agregar_si_no_existe('ventas', 'fk_ventas_vendedor',
  'ALTER TABLE ventas ADD CONSTRAINT fk_ventas_vendedor FOREIGN KEY (vendedor) REFERENCES usuarios (username) ON UPDATE CASCADE ON DELETE RESTRICT');

-- detalle_venta
CALL sigef_agregar_si_no_existe('detalle_venta', 'ck_detalle_cantidad',
  'ALTER TABLE detalle_venta ADD CONSTRAINT ck_detalle_cantidad CHECK (cantidad >= 1)');
CALL sigef_agregar_si_no_existe('detalle_venta', 'ck_detalle_precio',
  'ALTER TABLE detalle_venta ADD CONSTRAINT ck_detalle_precio CHECK (precio_unitario >= 0)');
CALL sigef_agregar_si_no_existe('detalle_venta', 'ck_detalle_subtotal',
  'ALTER TABLE detalle_venta ADD CONSTRAINT ck_detalle_subtotal CHECK (subtotal = precio_unitario * cantidad)');

DROP PROCEDURE IF EXISTS sigef_agregar_si_no_existe;

-- Las FK que creo Hibernate (productos.categoria_id, detalle_venta.venta_id,
-- detalle_venta.producto_id) se mantienen con su nombre generado (FK...)
-- y su regla por defecto (RESTRICT / NO ACTION), que ya protege el historial.
SELECT TABLE_NAME AS tabla, CONSTRAINT_NAME AS restriccion, CONSTRAINT_TYPE AS tipo
FROM information_schema.TABLE_CONSTRAINTS
WHERE TABLE_SCHEMA = DATABASE()
ORDER BY TABLE_NAME, CONSTRAINT_TYPE, CONSTRAINT_NAME;

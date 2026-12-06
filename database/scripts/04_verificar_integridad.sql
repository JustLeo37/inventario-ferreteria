-- =====================================================================
-- SIGEF - Script 04: verificacion de integridad de datos y relaciones
-- ---------------------------------------------------------------------
-- Revisa productos, categorias, ventas, detalles y usuarios.
-- Es solo de lectura: no modifica nada.
--
--   mysql -u sigef_app -p -t ferreteria < database/scripts/04_verificar_integridad.sql
--
-- Resultado 1 (resumen): una fila por control.
--   OK          -> no se encontraron registros con problemas
--   ERROR       -> datos inconsistentes; ver el detalle (resultados 2+)
--   ADVERTENCIA -> situacion permitida que conviene revisar
-- Ejecutarlo despues de restaurar un respaldo y antes de cada entrega.
-- =====================================================================

USE ferreteria;

-- ---------------------------------------------------------------------
-- 1. RESUMEN
-- ---------------------------------------------------------------------
SELECT control, tipo, registros,
       CASE WHEN registros = 0 THEN 'OK' ELSE tipo END AS resultado
FROM (
    -- Productos <-> categorias -------------------------------------
    SELECT '01 Productos con categoria_id inexistente' AS control, 'ERROR' AS tipo,
           (SELECT COUNT(*) FROM productos p
             LEFT JOIN categorias c ON c.id = p.categoria_id
             WHERE p.categoria_id IS NOT NULL AND c.id IS NULL) AS registros
    UNION ALL
    SELECT '02 Productos cuyo texto categoria no coincide con categoria_id', 'ERROR',
           (SELECT COUNT(*) FROM productos p
              JOIN categorias c ON c.id = p.categoria_id
             WHERE p.categoria IS NULL OR p.categoria <> c.nombre)
    UNION ALL
    SELECT '03 Productos sin categoria asignada', 'ADVERTENCIA',
           (SELECT COUNT(*) FROM productos WHERE categoria_id IS NULL)
    UNION ALL
    -- Productos: valores -------------------------------------------
    SELECT '04 Productos con precio o stock negativo o nulo', 'ERROR',
           (SELECT COUNT(*) FROM productos
             WHERE precio IS NULL OR precio < 0 OR stock IS NULL OR stock < 0)
    UNION ALL
    SELECT '05 Productos con nombre o marca vacios', 'ERROR',
           (SELECT COUNT(*) FROM productos
             WHERE TRIM(COALESCE(nombre, '')) = '' OR TRIM(COALESCE(marca, '')) = '')
    UNION ALL
    SELECT '06 Productos activos duplicados (mismo nombre y marca)', 'ADVERTENCIA',
           (SELECT COALESCE(SUM(n - 1), 0) FROM (
               SELECT COUNT(*) AS n FROM productos WHERE activo = TRUE
                GROUP BY LOWER(TRIM(nombre)), LOWER(TRIM(marca)) HAVING COUNT(*) > 1) d)
    UNION ALL
    -- Detalle de venta <-> venta / producto --------------------------
    SELECT '07 Detalles cuya venta no existe', 'ERROR',
           (SELECT COUNT(*) FROM detalle_venta d
             LEFT JOIN ventas v ON v.id = d.venta_id WHERE v.id IS NULL)
    UNION ALL
    SELECT '08 Detalles cuyo producto no existe', 'ERROR',
           (SELECT COUNT(*) FROM detalle_venta d
             LEFT JOIN productos p ON p.id = d.producto_id WHERE p.id IS NULL)
    UNION ALL
    SELECT '09 Detalles con cantidad < 1 o precio negativo', 'ERROR',
           (SELECT COUNT(*) FROM detalle_venta
             WHERE cantidad < 1 OR precio_unitario < 0)
    UNION ALL
    SELECT '10 Detalles con subtotal <> precio_unitario x cantidad', 'ERROR',
           (SELECT COUNT(*) FROM detalle_venta
             WHERE subtotal <> precio_unitario * cantidad)
    UNION ALL
    -- Ventas ---------------------------------------------------------
    SELECT '11 Ventas sin ningun detalle', 'ERROR',
           (SELECT COUNT(*) FROM ventas v
             WHERE NOT EXISTS (SELECT 1 FROM detalle_venta d WHERE d.venta_id = v.id))
    UNION ALL
    SELECT '12 Ventas cuyo total <> suma de subtotales', 'ERROR',
           (SELECT COUNT(*) FROM ventas v
              JOIN (SELECT venta_id, SUM(subtotal) AS suma
                      FROM detalle_venta GROUP BY venta_id) s ON s.venta_id = v.id
             WHERE v.total <> s.suma)
    UNION ALL
    SELECT '13 Ventas cuyo vendedor no existe en usuarios', 'ERROR',
           (SELECT COUNT(*) FROM ventas v
             LEFT JOIN usuarios u ON u.username = v.vendedor WHERE u.id IS NULL)
    UNION ALL
    SELECT '14 Ventas con fecha futura', 'ERROR',
           (SELECT COUNT(*) FROM ventas WHERE fecha > NOW() + INTERVAL 1 DAY)
    UNION ALL
    -- Usuarios -------------------------------------------------------
    SELECT '15 Usuarios con rol distinto de ADMIN/USER', 'ERROR',
           (SELECT COUNT(*) FROM usuarios WHERE rol NOT IN ('ADMIN', 'USER'))
    UNION ALL
    SELECT '16 Usuarios con clave sin cifrar (no BCrypt)', 'ERROR',
           (SELECT COUNT(*) FROM usuarios WHERE password NOT LIKE '$2%')
    UNION ALL
    -- Auditoria y soft delete (informativos) ---------------------------
    SELECT '17 Productos/ventas sin datos de auditoria', 'ADVERTENCIA',
           (SELECT COUNT(*) FROM productos WHERE created_by IS NULL OR created_date IS NULL)
         + (SELECT COUNT(*) FROM ventas    WHERE created_by IS NULL OR created_date IS NULL)
    UNION ALL
    SELECT '18 Productos inactivos con ventas (historial conservado)', 'ADVERTENCIA',
           (SELECT COUNT(DISTINCT p.id) FROM productos p
              JOIN detalle_venta d ON d.producto_id = p.id WHERE p.activo = FALSE)
) AS controles
ORDER BY control;

-- ---------------------------------------------------------------------
-- 2. DETALLE DE LOS REGISTROS CON PROBLEMAS
--    (cada consulta devuelve vacio si el control esta OK)
-- ---------------------------------------------------------------------

-- 02: texto de categoria desalineado
SELECT p.id, p.nombre, p.categoria AS texto_categoria,
       c.nombre AS categoria_real
FROM productos p
JOIN categorias c ON c.id = p.categoria_id
WHERE p.categoria IS NULL OR p.categoria <> c.nombre;

-- 03: productos sin categoria
SELECT id, nombre, marca, activo
FROM productos
WHERE categoria_id IS NULL;

-- 10: subtotal mal calculado
SELECT d.id, d.venta_id, d.producto_id, d.cantidad, d.precio_unitario,
       d.subtotal, d.precio_unitario * d.cantidad AS subtotal_esperado
FROM detalle_venta d
WHERE d.subtotal <> d.precio_unitario * d.cantidad;

-- 11 y 12: ventas sin detalle o con total incorrecto
SELECT v.id, v.fecha, v.vendedor, v.total,
       COALESCE(SUM(d.subtotal), 0) AS suma_detalles,
       COUNT(d.id)                  AS lineas
FROM ventas v
LEFT JOIN detalle_venta d ON d.venta_id = v.id
GROUP BY v.id, v.fecha, v.vendedor, v.total
HAVING COUNT(d.id) = 0 OR v.total <> COALESCE(SUM(d.subtotal), 0);

-- 13: vendedor desconocido
SELECT v.id, v.fecha, v.vendedor
FROM ventas v
LEFT JOIN usuarios u ON u.username = v.vendedor
WHERE u.id IS NULL;

-- ---------------------------------------------------------------------
-- 3. RESTRICCIONES DECLARADAS EN LA BASE (evidencia para el informe)
-- ---------------------------------------------------------------------
SELECT tc.TABLE_NAME      AS tabla,
       tc.CONSTRAINT_NAME AS restriccion,
       tc.CONSTRAINT_TYPE AS tipo
FROM information_schema.TABLE_CONSTRAINTS tc
WHERE tc.TABLE_SCHEMA = DATABASE()
ORDER BY tc.TABLE_NAME, FIELD(tc.CONSTRAINT_TYPE,
         'PRIMARY KEY', 'UNIQUE', 'FOREIGN KEY', 'CHECK'), tc.CONSTRAINT_NAME;

SELECT rc.TABLE_NAME            AS tabla,
       kcu.COLUMN_NAME          AS columna,
       rc.REFERENCED_TABLE_NAME AS referencia,
       kcu.REFERENCED_COLUMN_NAME AS columna_ref,
       rc.UPDATE_RULE           AS al_actualizar,
       rc.DELETE_RULE           AS al_eliminar
FROM information_schema.REFERENTIAL_CONSTRAINTS rc
JOIN information_schema.KEY_COLUMN_USAGE kcu
  ON kcu.CONSTRAINT_SCHEMA = rc.CONSTRAINT_SCHEMA
 AND kcu.CONSTRAINT_NAME   = rc.CONSTRAINT_NAME
 AND kcu.TABLE_NAME        = rc.TABLE_NAME
WHERE rc.CONSTRAINT_SCHEMA = DATABASE()
ORDER BY rc.TABLE_NAME, kcu.COLUMN_NAME;

-- ---------------------------------------------------------------------
-- 4. CONTEO GENERAL
-- ---------------------------------------------------------------------
SELECT 'categorias' AS tabla, COUNT(*) AS filas FROM categorias
UNION ALL SELECT 'productos (activos)',   COUNT(*) FROM productos WHERE activo = TRUE
UNION ALL SELECT 'productos (inactivos)', COUNT(*) FROM productos WHERE activo = FALSE
UNION ALL SELECT 'usuarios',              COUNT(*) FROM usuarios
UNION ALL SELECT 'ventas',                COUNT(*) FROM ventas
UNION ALL SELECT 'detalle_venta',         COUNT(*) FROM detalle_venta;

-- =====================================================================
-- SIGEF - Script 03: datos iniciales del catalogo
-- ---------------------------------------------------------------------
-- Carga categorias y productos de ejemplo para pruebas y demostracion.
-- Se puede ejecutar varias veces: no duplica registros.
--
--   mysql -u sigef_app -p ferreteria < database/scripts/03_datos_iniciales.sql
--
-- Usuarios: NO se insertan aqui. Al arrancar, la API crea 'admin'
-- (ADMIN) y 'vendedor' (USER) con la clave cifrada en BCrypt
-- (config/DataInitializer.java). Las ventas se registran por la API
-- (POST /api/ventas) para que pasen por la transaccion que descuenta
-- stock.
-- =====================================================================

USE ferreteria;
SET NAMES utf8mb4 COLLATE utf8mb4_0900_ai_ci;

START TRANSACTION;

-- ---------------------------------------------------------------------
-- 1. Categorias
-- ---------------------------------------------------------------------
INSERT IGNORE INTO categorias (nombre) VALUES
    ('Herramientas'),
    ('Electricidad'),
    ('Gasfiteria'),
    ('Pinturas'),
    ('Construccion'),
    ('Ferreteria general');

-- ---------------------------------------------------------------------
-- 2. Productos
--    categoria (texto) y categoria_id se toman de la misma fila de
--    'categorias', igual que lo hace ProductoService.guardarProducto().
-- ---------------------------------------------------------------------
INSERT INTO productos (nombre, marca, precio, stock, activo,
                       categoria, categoria_id, created_by, created_date)
SELECT d.nombre, d.marca, d.precio, d.stock, TRUE,
       c.nombre, c.id, 'script_inicial', NOW(6)
FROM (
          SELECT 'Martillo de una 16 oz'          AS nombre, 'Stanley'   AS marca,  38.90 AS precio,  25 AS stock, 'Herramientas'       AS cat
    UNION ALL SELECT 'Destornillador plano 1/4"',          'Truper',      9.50,  60, 'Herramientas'
    UNION ALL SELECT 'Taladro percutor 650 W',             'Bosch',     289.00,   8, 'Herramientas'
    UNION ALL SELECT 'Wincha 5 m',                         'Stanley',    22.90,  40, 'Herramientas'
    UNION ALL SELECT 'Cable THW 14 AWG (rollo 100 m)',     'Indeco',    165.00,  12, 'Electricidad'
    UNION ALL SELECT 'Interruptor simple',                 'Bticino',    11.90,  80, 'Electricidad'
    UNION ALL SELECT 'Foco LED 9 W',                       'Philips',     7.50, 150, 'Electricidad'
    UNION ALL SELECT 'Tubo PVC 1/2" x 5 m',                'Pavco',      14.80,  45, 'Gasfiteria'
    UNION ALL SELECT 'Llave de paso 1/2"',                 'Vainsa',     32.00,   4, 'Gasfiteria'
    UNION ALL SELECT 'Pintura latex blanco (galon)',       'CPP',        54.90,  30, 'Pinturas'
    UNION ALL SELECT 'Brocha 3"',                          'Tumi',        8.90,   3, 'Pinturas'
    UNION ALL SELECT 'Cemento Portland tipo I (42.5 kg)',  'Sol',        31.50, 100, 'Construccion'
    UNION ALL SELECT 'Clavos 2" (kg)',                     'Prodac',      7.20,  70, 'Ferreteria general'
    UNION ALL SELECT 'Candado 40 mm',                      'Yale',       45.00,   2, 'Ferreteria general'
) AS d
JOIN categorias c ON c.nombre = d.cat
WHERE NOT EXISTS (
    SELECT 1 FROM productos p
    WHERE p.nombre = d.nombre AND p.marca = d.marca
);

COMMIT;

-- Comprobacion
SELECT c.nombre AS categoria, COUNT(p.id) AS productos
FROM categorias c
LEFT JOIN productos p ON p.categoria_id = c.id
GROUP BY c.id, c.nombre
ORDER BY c.nombre;

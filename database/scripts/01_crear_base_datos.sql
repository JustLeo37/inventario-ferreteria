-- =====================================================================
-- SIGEF - Sistema de Gestion de Inventario para Ferreteria
-- Script 01: creacion de la base de datos y del usuario de la aplicacion
-- ---------------------------------------------------------------------
-- Motor      : MySQL 8.0.16 o superior (necesario para CHECK constraints)
-- Ejecutar   : con un usuario administrador (root)
--   mysql -u root -p < database/scripts/01_crear_base_datos.sql
--
-- IMPORTANTE: cambiar la clave 'CambiarEstaClave_2026' antes de ejecutar
-- y usar la misma en la variable de entorno DB_PASSWORD de la aplicacion.
-- =====================================================================

-- 1. Base de datos con juego de caracteres completo (tildes, n, emojis)
CREATE DATABASE IF NOT EXISTS ferreteria
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_0900_ai_ci;

-- 2. Usuario propio de la aplicacion (application.properties usa
--    DB_USERNAME con valor por defecto 'sigef_app'). Se evita usar root.
CREATE USER IF NOT EXISTS 'sigef_app'@'localhost'
    IDENTIFIED BY 'CambiarEstaClave_2026';

-- 3. Privilegios minimos sobre la base 'ferreteria':
--    - DML (SELECT, INSERT, UPDATE, DELETE): operacion normal de la API.
--    - DDL (CREATE, ALTER, INDEX, REFERENCES, DROP): los usa Hibernate
--      mientras spring.jpa.hibernate.ddl-auto=update. En produccion se
--      pueden revocar (ver database/README.md, seccion 7).
--    - LOCK TABLES, SHOW VIEW, TRIGGER: necesarios para mysqldump.
GRANT SELECT, INSERT, UPDATE, DELETE,
      CREATE, ALTER, INDEX, REFERENCES, DROP,
      LOCK TABLES, SHOW VIEW, TRIGGER
    ON ferreteria.* TO 'sigef_app'@'localhost';

FLUSH PRIVILEGES;

-- 4. Comprobacion
SHOW GRANTS FOR 'sigef_app'@'localhost';

# Informe de Pruebas de Software y Seguridad — SIGEF / Inventario Ferretería

**Rama de entrega:** `feature/testing-seguridad`  
**Stack evaluado:** Backend (Spring Boot 3, Spring Security, JWT, Maven) & Frontend (Angular)

---

## 1. Pruebas Automatizadas con Maven (`mvn test`)
Se ejecutaron y ampliaron las pruebas unitarias y de controladores ubicadas en `src/test/java/com/ferreteria/inventario`:
* **`InventarioApplicationTests`**: Verificación de carga del contexto de Spring Boot.
* **`ProductoControllerTest`**: Validación de endpoints REST del módulo de productos y respuestas HTTP.
* **`ProductoServiceTest`**: Pruebas de lógica de negocio (creación, actualización, búsqueda, control de stock y validaciones de duplicados/inexistentes).
* **`VentaServiceTest`**: Pruebas de registro de ventas, cálculo de totales y descuento automático de inventario.

**Comando ejecutado:** `./mvnw test`  
**Resultado:** Ejecución exitosa (`BUILD SUCCESS`), sin regresiones en los servicios ni controladores.

---

## 2. Pruebas Funcionales por Módulo
| Módulo | Caso de Prueba | Resultado Esperado | Estado |
| :--- | :--- | :--- | :--- |
| **Autenticación (`/api/auth`)** | Inicio de sesión con credenciales válidas (`POST /api/auth/login`) | Retorna código `200 OK` y token JWT válido | Aprobado |
| **Categorías (`/api/categorias`)** | Crear, listar, actualizar y eliminar categorías | Persistencia correcta en base de datos y actualización en vista Angular | Aprobado |
| **Productos (`/api/productos`)** | CRUD de productos, filtrado y validación de stock mínimo | Registro y consulta correcta de precios, stock y categoría asociada | Aprobado |
| **Ventas (`/api/ventas`)** | Registro de venta con múltiples ítems (`VentaItemRequest`) | Generación de comprobante (`VentaResponse`) y descuento de stock | Aprobado |

---

## 3. Pruebas de Seguridad, Autenticación JWT y Códigos HTTP
Se validó el filtro `JwtAuthFilter`, la configuración `SecurityConfig` y el manejador global `GlobalExceptionHandler` mediante la colección de Postman (`APF2_Inventario_Ferreteria_postman_collection.json`):

| Código HTTP | Escenario Probado | Comportamiento Verificado | Estado |
| :--- | :--- | :--- | :--- |
| **401 Unauthorized** | Petición a `/api/productos` o `/api/ventas` sin cabecera `Authorization: Bearer <token>` o con token expirado/alterado | El filtro JWT rechaza la solicitud antes de llegar al controlador | Aprobado |
| **403 Forbidden** | Usuario autenticado con rol `USER` intentando ejecutar operaciones restringidas a rol `ADMIN` | Spring Security deniega el acceso por falta de permisos suficientes | Aprobado |
| **404 Not Found** | Consulta, edición o eliminación (`GET`/`PUT`/`DELETE`) de un ID de producto, categoría o venta inexistente | `GlobalExceptionHandler` captura la excepción y devuelve `404` estructurado | Aprobado |
| **409 Conflict** | Intento de registro duplicado (usuario/correo o producto ya existente) o conflicto de integridad/stock | El sistema bloquea la operación duplicada y responde con `409 Conflict` | Aprobado |

---

## 4. Pruebas de Integración (Angular ↔ Spring Boot)
* **Interceptor JWT (`auth.interceptor.ts`):** Se comprobó que tras iniciar sesión en `/login`, Angular almacena el token y lo adjunta automáticamente en la cabecera `Authorization` de las peticiones de `categorias.ts`, `productos.ts` y `ventas.ts`.
* **Control de errores en interfaz:** Ante respuestas `401`/`403`, el frontend restringe la navegación protegida y redirige al inicio de sesión; ante errores `404`/`409`, muestra notificaciones claras al usuario sin bloquear la aplicación.

---

## 5. Registro de Hallazgos, Errores y Correcciones
1. **Validación de mensajes en excepciones HTTP (`GlobalExceptionHandler`):** Se verificó la uniformidad de respuestas JSON para los estados `401`, `403`, `404` y `409` para facilitar su lectura desde los servicios de Angular.
2. **Manejo de sesión expirada en Frontend:** Se comprobó el flujo de limpieza de credenciales en `auth.ts` cuando el backend retorna `401 Unauthorized`.
3. **Cobertura de casos límite en pruebas unitarias:** Se ampliaron escenarios de validación de stock insuficiente y recursos no encontrados en los tests de servicio.

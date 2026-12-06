
package com.ferreteria.inventario.security;

import com.ferreteria.inventario.exception.GlobalExceptionHandler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class SeguridadYExcepcionesTest {

    private static final String CLAVE_SECRETA_PRUEBA =
            "clave-secreta-de-prueba-con-mas-de-32-caracteres-123456";
    private static final long EXPIRACION_MS = 3_600_000L;

    private JwtUtil jwtUtil;
    private GlobalExceptionHandler exceptionHandler;

    @BeforeEach
    void setUp() {
        jwtUtil = new JwtUtil(CLAVE_SECRETA_PRUEBA, EXPIRACION_MS);
        exceptionHandler = new GlobalExceptionHandler();
    }

    @Test
    void generarYValidarTokenJwtCorrectamente() {
        String username = "admin@ferreteria.com";
        String token = jwtUtil.generarToken(username, "ADMIN");

        assertNotNull(token);
        assertTrue(jwtUtil.esValido(token));
        assertEquals(username, jwtUtil.obtenerUsername(token));
        assertEquals(EXPIRACION_MS, jwtUtil.getExpirationMs());
    }

    @Test
    void rechazarTokenJwtInvalidoOAlterado() {
        String token = jwtUtil.generarToken("user@ferreteria.com", "USER");
        String tokenAlterado = token + "manipulado";

        assertFalse(jwtUtil.esValido(tokenAlterado));
        assertFalse(jwtUtil.esValido("token.invalido.aqui"));
    }

    @Test
    void rechazarTokenExpirado() {
        JwtUtil jwtExpirado = new JwtUtil(CLAVE_SECRETA_PRUEBA, -1000L);
        String tokenVencido = jwtExpirado.generarToken(
                "admin@ferreteria.com", "ADMIN"
        );

        assertFalse(jwtExpirado.esValido(tokenVencido));
    }

    @Test
    void manejarError401NoAutorizado() {
        ResponseStatusException ex = new ResponseStatusException(
                HttpStatus.UNAUTHORIZED, "No autorizado"
        );

        ResponseEntity<Map<String, Object>> response =
                exceptionHandler.manejarResponseStatus(ex);

        assertEquals(HttpStatus.UNAUTHORIZED, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(401, response.getBody().get("status"));
    }

    @Test
    void manejarError403AccesoDenegado() {
        ResponseStatusException ex = new ResponseStatusException(
                HttpStatus.FORBIDDEN, "Acceso denegado para rol USER"
        );

        ResponseEntity<Map<String, Object>> response =
                exceptionHandler.manejarResponseStatus(ex);

        assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(403, response.getBody().get("status"));
    }

    @Test
    void manejarError404RecursoNoEncontrado() {
        ResponseStatusException ex = new ResponseStatusException(
                HttpStatus.NOT_FOUND, "Recurso no encontrado"
        );

        ResponseEntity<Map<String, Object>> response =
                exceptionHandler.manejarResponseStatus(ex);

        assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(404, response.getBody().get("status"));
    }

    @Test
    void manejarError409ConflictoDeDatos() {
        DataIntegrityViolationException ex =
                new DataIntegrityViolationException("Registro duplicado");

        ResponseEntity<Map<String, Object>> response =
                exceptionHandler.manejarIntegridad(ex);

        assertEquals(HttpStatus.CONFLICT, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(409, response.getBody().get("status"));
    }
}

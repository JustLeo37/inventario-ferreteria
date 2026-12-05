package com.ferreteria.inventario.security;

import com.ferreteria.inventario.exception.GlobalExceptionHandler;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;

import java.util.Map;
import java.util.NoSuchElementException;

import static org.junit.jupiter.api.Assertions.*;

class SeguridadYExcepcionesTest {

    private final JwtUtil jwtUtil = new JwtUtil();
    private final GlobalExceptionHandler exceptionHandler = new GlobalExceptionHandler();

    @Test
    void generarYValidarTokenJwtCorrectamente() {
        String username = "admin@ferreteria.com";
        String token = jwtUtil.generateToken(username);

        assertNotNull(token);
        assertEquals(username, jwtUtil.extractUsername(token));
        assertTrue(jwtUtil.validateToken(token, username));
    }

    @Test
    void rechazarTokenJwtConUsuarioIncorrecto() {
        String token = jwtUtil.generateToken("admin@ferreteria.com");

        assertFalse(jwtUtil.validateToken(token, "otro_usuario@ferreteria.com"));
    }

    @Test
    void manejarError401CredencialesInvalidas() {
        BadCredentialsException ex = new BadCredentialsException("Credenciales incorrectas");
        ResponseEntity> response = exceptionHandler.handleBadCredentials(ex);

        assertEquals(HttpStatus.UNAUTHORIZED, response.getStatusCode());
    }

    @Test
    void manejarError403AccesoDenegado() {
        AccessDeniedException ex = new AccessDeniedException("Acceso denegado para rol USER");
        ResponseEntity> response = exceptionHandler.handleAccessDenied(ex);

        assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode());
    }

    @Test
    void manejarError404RecursoNoEncontrado() {
        NoSuchElementException ex = new NoSuchElementException("Producto no encontrado");
        ResponseEntity> response = exceptionHandler.handleNotFound(ex);

        assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
    }

    @Test
    void manejarError409ConflictoDeDatos() {
        IllegalStateException ex = new IllegalStateException("Conflicto: recurso duplicado o stock insuficiente");
        ResponseEntity> response = exceptionHandler.handleConflict(ex);

        assertEquals(HttpStatus.CONFLICT, response.getStatusCode());
    }
}

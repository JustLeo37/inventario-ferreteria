package com.ferreteria.inventario.exception;

import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

// Prueba de cómo se responden las validaciones de Guava (IllegalArgumentException) desde la API
class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler manejador = new GlobalExceptionHandler();

    @Test
    void manejarDatoInvalido_debeResponder400ConElMensaje() {

        ResponseEntity<Map<String, Object>> respuesta = manejador
                .manejarDatoInvalido(new IllegalArgumentException("El nombre es obligatorio"));

        assertEquals(400, respuesta.getStatusCode().value());
        assertEquals("El nombre es obligatorio", respuesta.getBody().get("mensaje"));
    }

    @Test
    void manejarDatoInvalido_debeResponder400ConUnMensajeGenericoSiNoLoHay() {

        ResponseEntity<Map<String, Object>> respuesta = manejador
                .manejarDatoInvalido(new IllegalArgumentException());

        assertEquals(400, respuesta.getStatusCode().value());
        assertEquals("Petición inválida", respuesta.getBody().get("mensaje"));
    }
}

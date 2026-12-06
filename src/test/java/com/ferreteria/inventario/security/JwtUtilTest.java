package com.ferreteria.inventario.security;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JwtUtilTest {

    // Debe tener al menos 32 caracteres (HS256 lo exige)
    private static final String CLAVE = "clave-de-prueba-con-mas-de-32-caracteres";

    private final JwtUtil jwtUtil = new JwtUtil(CLAVE, 3600000);

    @Test
    void constructor_debeRechazarUnaClaveMuyCorta() {

        IllegalStateException error = assertThrows(
                IllegalStateException.class,
                () -> new JwtUtil("demasiado-corta", 3600000)
        );

        assertEquals("jwt.secret debe tener al menos 32 caracteres", error.getMessage());
    }

    @Test
    void tokenGenerado_debeSerValidoYDevolverElUsuario() {

        String token = jwtUtil.generarToken("admin", "ADMIN");

        assertTrue(jwtUtil.esValido(token));
        assertEquals("admin", jwtUtil.obtenerUsername(token));
    }

    @Test
    void tokenAlterado_noDebeSerValido() {

        String token = jwtUtil.generarToken("admin", "ADMIN");

        assertFalse(jwtUtil.esValido(token + "x"));
        assertFalse(jwtUtil.esValido(""));
    }
}

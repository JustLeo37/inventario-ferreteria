package com.ferreteria.inventario.config;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

// Prueba la configuración de CORS para el frontend Angular
class CorsConfigTest {

    private final CorsConfig corsConfig = new CorsConfig(List.of(
            "http://localhost:4200",
            "https://ferreteria.ejemplo.com"
    ));

    @Test
    void debePermitirLosOrigenesMetodosYCabecerasConfigurados() {

        CorsConfigurationSource fuente = corsConfig.corsConfigurationSource();

        CorsConfiguration config =
                fuente.getCorsConfiguration(peticion("OPTIONS", "/api/productos"));

        assertNotNull(config);

        // Orígenes exactos: los que están en la lista pasan, cualquier otro no
        assertNotNull(config.checkOrigin("http://localhost:4200"));
        assertNotNull(config.checkOrigin("https://ferreteria.ejemplo.com"));
        assertNull(config.checkOrigin("http://sitio-atacante.com"));

        // Métodos del CRUD; TRACE no está permitido
        assertNotNull(config.checkHttpMethod(HttpMethod.POST));
        assertNotNull(config.checkHttpMethod(HttpMethod.DELETE));
        assertNull(config.checkHttpMethod(HttpMethod.TRACE));

        // El frontend autentica con Authorization; no se aceptan cookies ni cabeceras raras
        assertEquals(List.of("Authorization", "Content-Type"), config.getAllowedHeaders());
    }

    @Test
    void noDebeAplicarCorsFueraDeApi() {

        CorsConfigurationSource fuente = corsConfig.corsConfigurationSource();

        // Swagger corre en el mismo origen que la API: no necesita CORS
        assertNull(fuente.getCorsConfiguration(peticion("GET", "/swagger-ui.html")));
        assertNull(fuente.getCorsConfiguration(peticion("GET", "/v3/api-docs")));
    }

    private static MockHttpServletRequest peticion(String metodo, String ruta) {
        MockHttpServletRequest request = new MockHttpServletRequest(metodo, ruta);
        request.setServletPath(ruta);
        return request;
    }
}

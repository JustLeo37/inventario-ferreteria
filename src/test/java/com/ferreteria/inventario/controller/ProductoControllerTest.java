package com.ferreteria.inventario.controller;

import com.ferreteria.inventario.model.Producto;
import com.ferreteria.inventario.service.ProductoExportService;
import com.ferreteria.inventario.service.ProductoService;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

// Prueba del punto Soft Delete:
// el PUT no debe actualizar productos desactivados
class ProductoControllerTest {

    @Test
    void actualizarProducto_noDebeReactivarUnProductoDesactivado() {

        // Arrange: preparar los objetos necesarios
        ProductoService productoService =
                Mockito.mock(ProductoService.class);

        ProductoExportService productoExportService =
                Mockito.mock(ProductoExportService.class);

        ProductoController productoController =
                new ProductoController(productoService, productoExportService);

        Producto datos = new Producto();
        datos.setNombre("Martillo pro");
        datos.setCategoria("Herramientas");
        datos.setMarca("Stanley");
        datos.setPrecio(30.00);
        datos.setStock(8);
        datos.setActivo(true); // Intentamos enviar activo = true

        // El producto está desactivado, por eso no aparece en la búsqueda
        Mockito.when(productoService.buscarPorId(3L))
                .thenReturn(Optional.empty());

        // Act: intentar actualizar el producto
        ResponseEntity<Producto> respuesta =
                productoController.actualizarProducto(3L, datos);

        // Assert: verificar que el controlador responda 404
        assertEquals(404, respuesta.getStatusCode().value());

        // Verificar que no se intente guardar el producto
        Mockito.verify(productoService, Mockito.never())
                .guardarProducto(Mockito.any(Producto.class));
    }

    // Exportación a Excel: el endpoint entrega un archivo .xlsx descargable
    @Test
    void exportarCatalogo_debeDevolverUnArchivoExcelDescargable() {

        // Arrange
        ProductoService productoService =
                Mockito.mock(ProductoService.class);

        ProductoExportService productoExportService =
                Mockito.mock(ProductoExportService.class);

        ProductoController productoController =
                new ProductoController(productoService, productoExportService);

        // Primeros bytes de un archivo .xlsx (en realidad es un ZIP)
        byte[] archivo = {0x50, 0x4B, 0x03, 0x04};

        Mockito.when(productoExportService.exportarCatalogo())
                .thenReturn(archivo);

        // Act
        ResponseEntity<byte[]> respuesta =
                productoController.exportarCatalogo();

        // Assert
        assertEquals(200, respuesta.getStatusCode().value());

        assertArrayEquals(archivo, respuesta.getBody());

        assertEquals("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                respuesta.getHeaders().getContentType().toString());

        assertTrue(respuesta.getHeaders().getFirst(HttpHeaders.CONTENT_DISPOSITION)
                .startsWith("attachment; filename=\"catalogo-productos-"));
    }

    // El PUT no debe borrar el texto de la categoría cuando el cuerpo lo omite
    @Test
    void actualizarProducto_debeConservarLaCategoriaCuandoElCuerpoLaOmite() {

        // Arrange
        ProductoService productoService =
                Mockito.mock(ProductoService.class);

        ProductoExportService productoExportService =
                Mockito.mock(ProductoExportService.class);

        ProductoController productoController =
                new ProductoController(productoService, productoExportService);

        Producto existente = new Producto();
        existente.setId(3L);
        existente.setNombre("Martillo de acero");
        existente.setCategoria("Herramientas");
        existente.setMarca("Stanley");
        existente.setPrecio(35.5);
        existente.setStock(20);

        Mockito.when(productoService.buscarPorId(3L))
                .thenReturn(Optional.of(existente));

        Mockito.when(productoService.guardarProducto(existente))
                .thenReturn(existente);

        // El cuerpo del PUT no trae 'categoria' ni 'categoriaRelacionada'
        Producto datos = new Producto();
        datos.setNombre("Martillo de acero");
        datos.setMarca("Stanley");
        datos.setPrecio(36.0);
        datos.setStock(18);

        // Act
        ResponseEntity<Producto> respuesta =
                productoController.actualizarProducto(3L, datos);

        // Assert: el texto de la categoría sigue intacto
        assertEquals(200, respuesta.getStatusCode().value());
        assertEquals("Herramientas", existente.getCategoria());
        assertEquals(36.0, existente.getPrecio());

        Mockito.verify(productoService).guardarProducto(existente);
    }
}
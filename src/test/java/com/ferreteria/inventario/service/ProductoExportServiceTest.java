package com.ferreteria.inventario.service;

import com.ferreteria.inventario.model.Producto;
import com.ferreteria.inventario.repository.ProductoRepository;
import org.apache.poi.xssf.usermodel.XSSFRow;
import org.apache.poi.xssf.usermodel.XSSFSheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

// Pruebas de la exportación del catálogo a Excel con Apache POI.
// El archivo generado se vuelve a abrir con POI para comprobar lo que realmente contiene.
class ProductoExportServiceTest {

    @Test
    void exportarCatalogo_debeGenerarUnExcelConEncabezadosYProductos() throws IOException {

        // Arrange
        ProductoRepository productoRepository = Mockito.mock(ProductoRepository.class);
        ProductoExportService servicio = new ProductoExportService(productoRepository);

        Mockito.when(productoRepository.findByActivoTrue()).thenReturn(List.of(
                producto(1L, "Martillo de acero", "Stanley", 35.5, 20, "Herramientas"),
                producto(2L, "Tornillo", "Unox", 0.5, 100, null)
        ));

        // Act
        byte[] archivo = servicio.exportarCatalogo();

        // Assert
        try (XSSFWorkbook libro = new XSSFWorkbook(new ByteArrayInputStream(archivo))) {

            XSSFSheet hoja = libro.getSheet("Catálogo");

            assertNotNull(hoja);
            assertEquals(3, hoja.getLastRowNum() + 1); // encabezados + 2 productos

            XSSFRow encabezados = hoja.getRow(0);
            assertEquals("ID", encabezados.getCell(0).getStringCellValue());
            assertEquals("Nombre", encabezados.getCell(1).getStringCellValue());
            assertEquals("Valor en stock", encabezados.getCell(6).getStringCellValue());

            XSSFRow martillo = hoja.getRow(1);
            assertEquals("Martillo de acero", martillo.getCell(1).getStringCellValue());
            assertEquals("Herramientas", martillo.getCell(3).getStringCellValue());
            assertEquals(35.5, martillo.getCell(4).getNumericCellValue());
            assertEquals(20.0, martillo.getCell(5).getNumericCellValue());
            assertEquals(710.0, martillo.getCell(6).getNumericCellValue());

            // Un producto sin categoría lleva una celda vacía, no la palabra "null"
            assertEquals("", hoja.getRow(2).getCell(3).getStringCellValue());
            assertEquals(50.0, hoja.getRow(2).getCell(6).getNumericCellValue());
        }
    }

    @Test
    void exportarCatalogo_sinProductos_debeGenerarSoloLosEncabezados() throws IOException {

        // Arrange
        ProductoRepository productoRepository = Mockito.mock(ProductoRepository.class);
        ProductoExportService servicio = new ProductoExportService(productoRepository);

        Mockito.when(productoRepository.findByActivoTrue()).thenReturn(List.of());

        // Act
        byte[] archivo = servicio.exportarCatalogo();

        // Assert
        try (XSSFWorkbook libro = new XSSFWorkbook(new ByteArrayInputStream(archivo))) {

            XSSFSheet hoja = libro.getSheet("Catálogo");

            assertEquals(1, hoja.getLastRowNum() + 1);
            assertEquals("Nombre", hoja.getRow(0).getCell(1).getStringCellValue());
        }
    }

    private static Producto producto(Long id, String nombre, String marca,
                                     double precio, int stock, String categoria) {
        Producto producto = new Producto();
        producto.setId(id);
        producto.setNombre(nombre);
        producto.setMarca(marca);
        producto.setPrecio(precio);
        producto.setStock(stock);
        producto.setCategoria(categoria);
        return producto;
    }
}


package com.ferreteria.inventario.service;

import com.ferreteria.inventario.model.Categoria;
import com.ferreteria.inventario.model.Producto;
import com.ferreteria.inventario.repository.ProductoRepository;
import org.apache.commons.lang3.StringUtils;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.xssf.usermodel.XSSFCell;
import org.apache.poi.xssf.usermodel.XSSFCellStyle;
import org.apache.poi.xssf.usermodel.XSSFFont;
import org.apache.poi.xssf.usermodel.XSSFRow;
import org.apache.poi.xssf.usermodel.XSSFSheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;

// Genera el catálogo en formato Excel (.xlsx) con Apache POI
@Service
public class ProductoExportService {

    private static final Logger log = LoggerFactory.getLogger(ProductoExportService.class);

    private static final String NOMBRE_HOJA = "Catálogo";

    private static final String[] ENCABEZADOS =
            {"ID", "Nombre", "Marca", "Categoría", "Precio", "Stock", "Valor en stock"};

    // Ancho de cada columna, medido en caracteres
    private static final int[] ANCHOS_COLUMNAS = {8, 40, 20, 25, 12, 10, 18};

    private final ProductoRepository productoRepository;

    public ProductoExportService(ProductoRepository productoRepository) {
        this.productoRepository = productoRepository;
    }

    /**
     * Devuelve el catálogo (productos activos) como archivo Excel.
     *
     * @return contenido del archivo .xlsx
     */
    @Transactional(readOnly = true)
    public byte[] exportarCatalogo() {

        // Mismo filtro que el listado: solo productos activos
        List<Producto> productos = productoRepository.findByActivoTrue();

        byte[] archivo = generarExcel(productos);

        Authentication autenticacion = SecurityContextHolder.getContext().getAuthentication();

        log.info("Catálogo exportado a Excel por '{}': {} productos",
                autenticacion != null ? autenticacion.getName() : "desconocido",
                productos.size());

        return archivo;
    }

    private byte[] generarExcel(List<Producto> productos) {

        try (XSSFWorkbook libro = new XSSFWorkbook()) {

            XSSFSheet hoja = libro.createSheet(NOMBRE_HOJA);
            XSSFCellStyle estiloEncabezado = estiloEncabezado(libro);
            XSSFCellStyle estiloMoneda = estiloMoneda(libro);

            XSSFRow encabezado = hoja.createRow(0);

            for (int columna = 0; columna < ENCABEZADOS.length; columna++) {
                XSSFCell celda = encabezado.createCell(columna);
                celda.setCellValue(ENCABEZADOS[columna]);
                celda.setCellStyle(estiloEncabezado);
                hoja.setColumnWidth(columna, ANCHOS_COLUMNAS[columna] * 256);
            }

            int numeroFila = 1;

            for (Producto producto : productos) {

                XSSFRow fila = hoja.createRow(numeroFila++);

                // CAMBIO: reemplazo de ObjectUtils.defaultIfNull()
                // por comprobaciones nativas de Java para evitar advertencias.
                double precio = producto.getPrecio() != null
                        ? producto.getPrecio() : 0.0;

                int stock = producto.getStock() != null
                        ? producto.getStock() : 0;

                fila.createCell(0).setCellValue(producto.getId());
                fila.createCell(1).setCellValue(StringUtils.defaultString(producto.getNombre()));
                fila.createCell(2).setCellValue(StringUtils.defaultString(producto.getMarca()));
                fila.createCell(3).setCellValue(nombreCategoria(producto));

                XSSFCell celdaPrecio = fila.createCell(4);
                celdaPrecio.setCellValue(precio);
                celdaPrecio.setCellStyle(estiloMoneda);

                fila.createCell(5).setCellValue(stock);

                XSSFCell celdaValor = fila.createCell(6);
                celdaValor.setCellValue(precio * stock);
                celdaValor.setCellStyle(estiloMoneda);
            }

            // Deja fija la fila de encabezados al hacer scroll
            hoja.createFreezePane(0, 1);

            ByteArrayOutputStream salida = new ByteArrayOutputStream();
            libro.write(salida);

            return salida.toByteArray();

        } catch (IOException e) {
            throw new UncheckedIOException(
                    "No se pudo generar el archivo Excel del catálogo", e
            );
        }
    }

    // Prefiere el nombre de la categoría relacionada;
    // si no existe, usa el texto suelto o una celda vacía.
    private static String nombreCategoria(Producto producto) {
        Categoria categoria = producto.getCategoriaRelacionada();
        String nombre = categoria != null
                ? categoria.getNombre()
                : producto.getCategoria();

        return StringUtils.defaultString(nombre);
    }

    private static XSSFCellStyle estiloEncabezado(XSSFWorkbook libro) {
        XSSFFont fuente = libro.createFont();
        fuente.setBold(true);

        XSSFCellStyle estilo = libro.createCellStyle();
        estilo.setFont(fuente);
        estilo.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());
        estilo.setFillPattern(FillPatternType.SOLID_FOREGROUND);

        return estilo;
    }

    private static XSSFCellStyle estiloMoneda(XSSFWorkbook libro) {
        XSSFCellStyle estilo = libro.createCellStyle();
        estilo.setDataFormat(libro.createDataFormat().getFormat("#,##0.00"));

        return estilo;
    }
}

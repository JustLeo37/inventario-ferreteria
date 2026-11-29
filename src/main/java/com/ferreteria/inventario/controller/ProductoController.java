package com.ferreteria.inventario.controller;

import com.ferreteria.inventario.dto.PaginaResponse;
import com.ferreteria.inventario.dto.VentaItemRequest;
import com.ferreteria.inventario.model.Producto;
import com.ferreteria.inventario.service.ProductoExportService;
import com.ferreteria.inventario.service.ProductoService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.apache.commons.lang3.time.DateFormatUtils;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/productos")
@Tag(name = "3. Productos", description = "CRUD de productos y consultas JPQL. Consultas: ADMIN y USER. Crear, editar y eliminar: solo ADMIN.")
@ApiResponses({
        @ApiResponse(responseCode = "401", description = "Sin token, o token inválido/expirado", content = @Content),
        @ApiResponse(responseCode = "403", description = "El rol del usuario no tiene permiso para esta operación", content = @Content)
})
public class ProductoController {

    private static final String EJEMPLO_PRODUCTO = """
            {
              "nombre": "Martillo de acero",
              "marca": "Stanley",
              "precio": 35.5,
              "stock": 20,
              "categoriaRelacionada": { "id": 1 }
            }""";

    private static final String TIPO_XLSX = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";

    // %s se reemplaza por la fecha y hora de la exportación
    private static final String NOMBRE_ARCHIVO = "catalogo-productos-%s.xlsx";

    private final ProductoService productoService;
    private final ProductoExportService productoExportService;

    public ProductoController(ProductoService productoService,
                              ProductoExportService productoExportService) {
        this.productoService = productoService;
        this.productoExportService = productoExportService;
    }

    @Operation(summary = "Listar productos", description = "Devuelve todos los productos. Roles: ADMIN, USER.")
    @ApiResponse(responseCode = "200", description = "Lista de productos")
    @GetMapping
    public List<Producto> listarProductos() {
        return productoService.listarProductos();
    }

    @Operation(summary = "Listar productos paginados y ordenados", description = "Roles: ADMIN, USER. Tamaño máximo de página: 50.")
    @ApiResponse(responseCode = "200", description = "Página de productos")
    @GetMapping("/paginado")
    public PaginaResponse<Producto> listarPaginado(
            @Parameter(description = "Número de página (empieza en 0)", example = "0")
            @RequestParam(defaultValue = "0") int pagina,
            @Parameter(description = "Cantidad de productos por página (1 a 50)", example = "5")
            @RequestParam(defaultValue = "5") int tamanio,
            @Parameter(description = "Campo de orden: nombre, precio, stock o marca", example = "precio")
            @RequestParam(defaultValue = "nombre") String ordenarPor) {
        return productoService.listarPaginado(pagina, tamanio, ordenarPor);
    }

    // ---- Endpoints que usan las consultas JPQL ----

    @Operation(summary = "Buscar productos por nombre",
            description = "Búsqueda parcial por nombre (JPQL). Roles: ADMIN, USER. Un texto vacío responde 400.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Productos encontrados"),
            @ApiResponse(responseCode = "400", description = "Texto de búsqueda vacío", content = @Content)
    })
    @GetMapping("/buscar")
    public List<Producto> buscarPorNombre(
            @Parameter(description = "Texto a buscar en el nombre", example = "martillo")
            @RequestParam String nombre) {
        return productoService.buscarPorNombre(nombre);
    }

    @Operation(summary = "Listar productos de una categoría", description = "Filtra por nombre de categoría (JPQL). Roles: ADMIN, USER.")
    @ApiResponse(responseCode = "200", description = "Productos de la categoría")
    @GetMapping("/categoria/{nombre}")
    public List<Producto> buscarPorCategoria(
            @Parameter(description = "Nombre de la categoría", example = "Herramientas")
            @PathVariable String nombre) {
        return productoService.buscarPorCategoria(nombre);
    }

    @Operation(summary = "Productos con stock bajo", description = "Productos con stock menor o igual al umbral (JPQL). Roles: ADMIN, USER.")
    @ApiResponse(responseCode = "200", description = "Productos con stock bajo")
    @GetMapping("/stock-bajo")
    public List<Producto> stockBajo(
            @Parameter(description = "Umbral de stock", example = "5")
            @RequestParam(defaultValue = "5") Integer umbral) {
        return productoService.listarStockBajo(umbral);
    }

    @Operation(summary = "Valor total del inventario", description = "Suma de precio × stock de todos los productos (JPQL). Roles: ADMIN, USER.")
    @ApiResponse(responseCode = "200", description = "Valor total",
            content = @Content(mediaType = "application/json",
                    examples = @ExampleObject(value = """
                            { "valorTotal": 1250.5 }""")))
    @GetMapping("/valor-inventario")
    public Map<String, Double> valorInventario() {
        return Map.of("valorTotal", productoService.valorTotalInventario());
    }

    // ---- Exportación a Excel ----

    @Operation(summary = "Exportar catálogo a Excel",
            description = "Descarga un archivo .xlsx con los productos activos, su precio, stock y valor en stock. "
                    + "Roles: ADMIN, USER.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Archivo Excel",
                    content = @Content(mediaType = TIPO_XLSX,
                            schema = @Schema(type = "string", format = "binary"))),
            @ApiResponse(responseCode = "401", description = "Sin token, o token inválido/expirado", content = @Content),
            @ApiResponse(responseCode = "403", description = "El rol del usuario no tiene permiso para esta operación", content = @Content)
    })
    @GetMapping("/exportar")
    public ResponseEntity<byte[]> exportarCatalogo() {

        byte[] archivo = productoExportService.exportarCatalogo();

        String nombreArchivo = String.format(NOMBRE_ARCHIVO,
                DateFormatUtils.format(new Date(), "yyyyMMdd-HHmmss"));

        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(TIPO_XLSX))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(nombreArchivo, StandardCharsets.UTF_8).build().toString())
                .body(archivo);
    }

    // ---- Proceso transaccional ----

    @Operation(summary = "Registrar venta (versión anterior)", deprecated = true,
            description = "Se mantiene por compatibilidad. Use POST /api/ventas, que además guarda el historial de la venta. Roles: ADMIN, USER.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Venta registrada y stock descontado"),
            @ApiResponse(responseCode = "400", description = "Venta vacía o cantidad inválida", content = @Content),
            @ApiResponse(responseCode = "404", description = "No existe alguno de los productos", content = @Content),
            @ApiResponse(responseCode = "409", description = "Stock insuficiente: no se descuenta nada (rollback)", content = @Content)
    })
    @PostMapping("/venta")
    public Map<String, Object> registrarVenta(@RequestBody List<VentaItemRequest> items) {
        double total = productoService.registrarVenta(items);
        return Map.of("mensaje", "Venta registrada correctamente", "total", total);
    }

    // ---- CRUD ----

    @Operation(summary = "Obtener producto por id", description = "Roles: ADMIN, USER.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Producto encontrado"),
            @ApiResponse(responseCode = "404", description = "No existe el producto", content = @Content)
    })
    @GetMapping("/{id}")
    public ResponseEntity<Producto> buscarPorId(
            @Parameter(description = "Id del producto", example = "1") @PathVariable Long id) {
        return productoService.buscarPorId(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @Operation(summary = "Crear producto",
            description = "Rol: ADMIN. El campo 'categoria' (texto) se completa solo a partir de 'categoriaRelacionada.id'.")
    @io.swagger.v3.oas.annotations.parameters.RequestBody(description = "Datos del producto",
            content = @Content(mediaType = "application/json",
                    examples = @ExampleObject(value = EJEMPLO_PRODUCTO)))
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Producto creado"),
            @ApiResponse(responseCode = "400", description = "Datos inválidos (nombre/marca vacíos, precio o stock negativos, categoría inexistente)", content = @Content)
    })
    @PostMapping
    public Producto guardarProducto(@Valid @RequestBody Producto producto) {
        return productoService.guardarProducto(producto);
    }

    @Operation(summary = "Actualizar producto", description = "Rol: ADMIN.")
    @io.swagger.v3.oas.annotations.parameters.RequestBody(description = "Datos actualizados del producto",
            content = @Content(mediaType = "application/json",
                    examples = @ExampleObject(value = EJEMPLO_PRODUCTO)))
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Producto actualizado"),
            @ApiResponse(responseCode = "400", description = "Datos inválidos", content = @Content),
            @ApiResponse(responseCode = "404", description = "No existe el producto", content = @Content)
    })
    @PutMapping("/{id}")
    public ResponseEntity<Producto> actualizarProducto(
            @Parameter(description = "Id del producto", example = "1") @PathVariable Long id,
            @Valid @RequestBody Producto producto) {

        return productoService.buscarPorId(id)
                .map(productoExistente -> {

                    productoExistente.setNombre(producto.getNombre());
                    productoExistente.setCategoria(producto.getCategoria());
                    productoExistente.setMarca(producto.getMarca());
                    productoExistente.setPrecio(producto.getPrecio());
                    productoExistente.setStock(producto.getStock());
                    if (producto.getCategoriaRelacionada() != null) {
                        productoExistente.setCategoriaRelacionada(producto.getCategoriaRelacionada());
                    }

                    return ResponseEntity.ok(
                            productoService.guardarProducto(productoExistente)
                    );
                })
                .orElse(ResponseEntity.notFound().build());
    }

    @Operation(summary = "Desactivar producto",
            description = "Borrado lógico (soft delete): el producto se desactiva y sale del catálogo, "
                    + "pero se conserva para el historial de ventas. Rol: ADMIN.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Producto desactivado"),
            @ApiResponse(responseCode = "404", description = "No existe el producto", content = @Content)
    })
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminarProducto(
            @Parameter(description = "Id del producto", example = "1") @PathVariable Long id) {

        if (productoService.buscarPorId(id).isPresent()) {
            productoService.eliminarProducto(id);
            return ResponseEntity.noContent().build();
        }

        return ResponseEntity.notFound().build();
    }
}

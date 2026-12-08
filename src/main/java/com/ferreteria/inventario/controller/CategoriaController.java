package com.ferreteria.inventario.controller;

import com.ferreteria.inventario.model.Categoria;
import com.ferreteria.inventario.service.CategoriaService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import io.swagger.v3.oas.annotations.Parameter;
import com.ferreteria.inventario.model.Producto;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/categorias")
@Tag(name = "2. Categorías", description = "Consulta (ADMIN, USER) y registro (solo ADMIN) de categorías")
@ApiResponses({
        @ApiResponse(responseCode = "401", description = "Sin token, o token inválido/expirado", content = @Content),
        @ApiResponse(responseCode = "403", description = "El rol del usuario no tiene permiso para esta operación", content = @Content)
})
public class CategoriaController {

    private final CategoriaService categoriaService;

    public CategoriaController(CategoriaService categoriaService) {
        this.categoriaService = categoriaService;
    }

    @Operation(summary = "Listar categorías", description = "Roles permitidos: ADMIN, USER.")
    @ApiResponse(responseCode = "200", description = "Lista de categorías")
    @GetMapping
    public List<Categoria> getAllCategorias() {
        return categoriaService.listarCategorias();
    }

    @Operation(summary = "Crear categoría", description = "Rol permitido: ADMIN. El id se genera automáticamente. "
            + "El nombre se recorta y no puede estar vacío ni superar 255 caracteres.")
    @io.swagger.v3.oas.annotations.parameters.RequestBody(description = "Nombre de la nueva categoría",
            content = @Content(mediaType = "application/json",
                    examples = @ExampleObject(value = """
                            { "nombre": "Herramientas" }""")))
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Categoría creada"),
            @ApiResponse(responseCode = "400", description = "Nombre vacío o demasiado largo, o JSON inválido", content = @Content),
            @ApiResponse(responseCode = "409", description = "Ya existe una categoría con ese nombre", content = @Content)
    })
    @PostMapping
    public ResponseEntity<Categoria> guardarCategoria(@Valid @RequestBody Categoria categoria) {
        Categoria guardada = categoriaService.guardarCategoria(categoria);

        return ResponseEntity.created(URI.create("/api/categorias/" + guardada.getId())).body(guardada);
    }
        @Operation(summary = "Obtener categoría por id", description = "Roles permitidos: ADMIN, USER.")
@ApiResponses({
        @ApiResponse(responseCode = "200", description = "Categoría encontrada"),
        @ApiResponse(responseCode = "404", description = "La categoría no existe", content = @Content)
})
@GetMapping("/{id}")
public Categoria obtenerCategoria(@Parameter(description = "Id de la categoría", example = "1") @PathVariable Long id) {
    return categoriaService.obtenerCategoria(id);
}

@Operation(summary = "Actualizar categoría", description = "Rol permitido: ADMIN. Modifica el nombre de una categoría existente.")
@ApiResponses({
        @ApiResponse(responseCode = "200", description = "Categoría actualizada"),
        @ApiResponse(responseCode = "400", description = "Nombre vacío o demasiado largo, o JSON inválido", content = @Content),
        @ApiResponse(responseCode = "404", description = "La categoría no existe", content = @Content),
        @ApiResponse(responseCode = "409", description = "Ya existe una categoría con ese nombre", content = @Content)
})
@PutMapping("/{id}")
public Categoria actualizarCategoria(@Parameter(description = "Id de la categoría", example = "1") @PathVariable Long id,
                                     @Valid @RequestBody Categoria categoria) {
    return categoriaService.actualizarCategoria(id, categoria);
}
        @Operation(summary = "Listar productos de una categoría", description = "Roles permitidos: ADMIN, USER. Devuelve los productos activos de la categoría.")
@ApiResponses({
        @ApiResponse(responseCode = "200", description = "Productos de la categoría"),
        @ApiResponse(responseCode = "404", description = "La categoría no existe", content = @Content)
})
@GetMapping("/{id}/productos")
public List<Producto> listarProductosPorCategoria(@Parameter(description = "Id de la categoría", example = "1") @PathVariable Long id) {
    return categoriaService.listarProductosPorCategoria(id);
}

@Operation(summary = "Eliminar categoría", description = "Rol permitido: ADMIN. Solo se puede eliminar una categoría sin productos asociados.")
@ApiResponses({
        @ApiResponse(responseCode = "204", description = "Categoría eliminada"),
        @ApiResponse(responseCode = "404", description = "La categoría no existe", content = @Content),
        @ApiResponse(responseCode = "409", description = "La categoría tiene productos asociados", content = @Content)
})
@DeleteMapping("/{id}")
public ResponseEntity<Void> eliminarCategoria(@Parameter(description = "Id de la categoría", example = "1") @PathVariable Long id) {
    categoriaService.eliminarCategoria(id);
    return ResponseEntity.noContent().build();
}
}

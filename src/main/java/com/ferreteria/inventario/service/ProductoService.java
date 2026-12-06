
package com.ferreteria.inventario.service;

import com.ferreteria.inventario.dto.PaginaResponse;
import com.ferreteria.inventario.model.Categoria;
import com.ferreteria.inventario.model.Producto;
import com.ferreteria.inventario.repository.CategoriaRepository;
import com.ferreteria.inventario.repository.ProductoRepository;
import com.google.common.base.Preconditions;
import com.google.common.base.Strings;
import com.google.common.collect.ImmutableSet;
import com.google.common.primitives.Ints;

import org.apache.commons.lang3.StringUtils;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Optional;
import java.util.Set;

@Service
public class ProductoService {

    private static final Logger log = LoggerFactory.getLogger(ProductoService.class);

    // Campos por los que se permite ordenar el listado paginado
    private static final Set<String> CAMPOS_ORDEN_PERMITIDOS = ImmutableSet.of("nombre", "precio", "stock", "marca");

    private final ProductoRepository productoRepository;
    private final CategoriaRepository categoriaRepository;

    public ProductoService(ProductoRepository productoRepository,
                           CategoriaRepository categoriaRepository) {
        this.productoRepository = productoRepository;
        this.categoriaRepository = categoriaRepository;
    }

    // ---------- Consultas (solo lectura) ----------

    @Transactional(readOnly = true)
    public List<Producto> listarProductos() {
        return productoRepository.findByActivoTrue();
    }

    @Transactional(readOnly = true)
    public PaginaResponse<Producto> listarPaginado(
            int pagina, int tamanio, String ordenarPor) {

        // Un campo que no está en la lista (o que viene vacío) se cambia por el orden por defecto
        String campo = StringUtils.trimToEmpty(ordenarPor);

        campo = CAMPOS_ORDEN_PERMITIDOS.contains(campo)
                ? campo : "nombre";

        // Deja el tamaño de página entre 1 y 50
        int tam = Ints.constrainToRange(tamanio, 1, 50);

        var resultado = productoRepository.findByActivoTrue(
                PageRequest.of(
                        Math.max(pagina, 0),
                        tam,
                        Sort.by(campo)
                )
        );

        return PaginaResponse.desde(resultado);
    }

    @Transactional(readOnly = true)
    public Optional<Producto> buscarPorId(Long id) {
        return productoRepository.findByIdAndActivoTrue(id);
    }

    @Transactional(readOnly = true)
    public List<Producto> buscarPorNombre(String texto) {

        // Un texto vacío haría que la búsqueda devuelva todos los productos: se rechaza antes de consultar
        String textoBusqueda = StringUtils.trimToEmpty(Strings.nullToEmpty(texto));

        Preconditions.checkArgument(StringUtils.isNotBlank(textoBusqueda),
                "Debe indicar un texto para buscar (parámetro nombre)");

        return productoRepository.buscarPorNombre(textoBusqueda);
    }

    @Transactional(readOnly = true)
    public List<Producto> buscarPorCategoria(String nombreCategoria) {
        return productoRepository.buscarPorNombreCategoria(nombreCategoria);
    }

    @Transactional(readOnly = true)
    public List<Producto> listarStockBajo(Integer umbral) {
        return productoRepository.buscarStockBajo(umbral);
    }

    @Transactional(readOnly = true)
    public Double valorTotalInventario() {
        return productoRepository.calcularValorInventario();
    }

    // ---------- Escritura ----------

    @Transactional
    public Producto guardarProducto(Producto producto) {

        // Commons Lang deja los textos limpios (sin espacios sobrantes) y Guava rechaza los vacíos
        String nombre = StringUtils.normalizeSpace(producto.getNombre());
        String marca = StringUtils.normalizeSpace(producto.getMarca());

        Preconditions.checkArgument(StringUtils.isNotBlank(nombre), "El nombre es obligatorio");

        producto.setNombre(nombre);
        producto.setMarca(marca);

        if (producto.getCategoriaRelacionada() != null) {

            Long categoriaId = producto.getCategoriaRelacionada().getId();

            if (categoriaId == null) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Debe proporcionar el ID de la categoria"
                );
            }

            Categoria categoria = categoriaRepository.findById(categoriaId)
                    .orElseThrow(() -> new ResponseStatusException(
                            HttpStatus.BAD_REQUEST,
                            "La categoria indicada no existe"
                    ));

            producto.setCategoriaRelacionada(categoria);
            producto.setCategoria(categoria.getNombre());
        }

        Producto guardado = productoRepository.save(producto);

        log.info("Producto guardado: id={} nombre='{}'", guardado.getId(), guardado.getNombre());

        return guardado;
    }

    @Transactional
    public void eliminarProducto(Long id) {

        Producto producto = productoRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "No existe el producto con id " + id
                ));

        producto.setActivo(false);
        productoRepository.save(producto);

        log.info("Producto desactivado (soft delete): id={}", id);
    }
}

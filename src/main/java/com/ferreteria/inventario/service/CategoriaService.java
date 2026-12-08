package com.ferreteria.inventario.service;

import com.ferreteria.inventario.model.Categoria;
import com.ferreteria.inventario.model.Producto;
import com.ferreteria.inventario.repository.CategoriaRepository;
import com.ferreteria.inventario.repository.ProductoRepository;
import com.google.common.base.Preconditions;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

// Categorías: la limpieza de textos usa Commons Lang y las validaciones Guava (Preconditions)
@Service
public class CategoriaService {

    private static final Logger log = LoggerFactory.getLogger(CategoriaService.class);

    // Hibernate crea la columna nombre como varchar(255): un texto más largo lo rechazaría la base de datos
    private static final int LARGO_MAXIMO_NOMBRE = 255;

    private final CategoriaRepository categoriaRepository;
    private final ProductoRepository productoRepository;

    public CategoriaService(CategoriaRepository categoriaRepository,
                            ProductoRepository productoRepository) {
        this.categoriaRepository = categoriaRepository;
        this.productoRepository = productoRepository;
    }

    @Transactional(readOnly = true)
    public List<Categoria> listarCategorias() {
        return categoriaRepository.findAll();
    }

    @Transactional(readOnly = true)
    public Categoria obtenerCategoria(Long id) {
        return categoriaRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "La categoría no existe"));
    }

    @Transactional
    public Categoria guardarCategoria(Categoria categoria) {

        // Recorta los extremos y deja un solo espacio entre palabras
        String nombre = StringUtils.normalizeSpace(categoria.getNombre());

        // Si no se cumplen, Guava lanza IllegalArgumentException y GlobalExceptionHandler la responde con 400
        Preconditions.checkArgument(StringUtils.isNotBlank(nombre), "El nombre de la categoría es obligatorio");
        Preconditions.checkArgument(nombre.length() <= LARGO_MAXIMO_NOMBRE,
                "El nombre debe tener como máximo %s caracteres", LARGO_MAXIMO_NOMBRE);

        // Un id enviado por el cliente se ignora: siempre se crea una categoría nueva
        categoria.setId(null);
        categoria.setNombre(nombre);

        Categoria guardada = categoriaRepository.save(categoria);

        log.info("Categoría guardada: id={} nombre='{}'", guardada.getId(), guardada.getNombre());

        return guardada;
    }

    @Transactional
    public Categoria actualizarCategoria(Long id, Categoria categoria) {
        Categoria existente = obtenerCategoria(id);

        String nombre = StringUtils.normalizeSpace(categoria.getNombre());

        Preconditions.checkArgument(StringUtils.isNotBlank(nombre), "El nombre de la categoría es obligatorio");
        Preconditions.checkArgument(nombre.length() <= LARGO_MAXIMO_NOMBRE,
                "El nombre debe tener como máximo %s caracteres", LARGO_MAXIMO_NOMBRE);

        existente.setNombre(nombre);

        Categoria actualizada = categoriaRepository.save(existente);

        log.info("Categoría actualizada: id={} nombre='{}'", actualizada.getId(), actualizada.getNombre());

        return actualizada;
    }

    @Transactional(readOnly = true)
    public List<Producto> listarProductosPorCategoria(Long id) {
        obtenerCategoria(id);
        return productoRepository.findByCategoriaRelacionadaIdAndActivoTrue(id);
    }

    @Transactional
    public void eliminarCategoria(Long id) {
        Categoria existente = obtenerCategoria(id);

        if (productoRepository.existsByCategoriaRelacionadaId(id)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "No se puede eliminar una categoría con productos asociados");
        }

        categoriaRepository.delete(existente);

        log.info("Categoría eliminada: id={} nombre='{}'", existente.getId(), existente.getNombre());
    }
}

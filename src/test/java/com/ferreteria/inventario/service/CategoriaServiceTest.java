package com.ferreteria.inventario.service;

import com.ferreteria.inventario.model.Categoria;
import com.ferreteria.inventario.repository.CategoriaRepository;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import com.ferreteria.inventario.repository.ProductoRepository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

// Pruebas de las validaciones con Guava y de la limpieza de textos con Commons Lang
class CategoriaServiceTest {

    private final CategoriaRepository categoriaRepository =
        Mockito.mock(CategoriaRepository.class);

   private final ProductoRepository productoRepository =
        Mockito.mock(ProductoRepository.class);

    private final CategoriaService categoriaService =
        new CategoriaService(categoriaRepository, productoRepository);


    @Test
    void guardarCategoria_debeRechazarNombreVacio() {

        Categoria categoria = new Categoria();
        categoria.setNombre("   ");

        IllegalArgumentException error = assertThrows(
                IllegalArgumentException.class,
                () -> categoriaService.guardarCategoria(categoria)
        );

        assertEquals("El nombre de la categoría es obligatorio", error.getMessage());

        Mockito.verify(categoriaRepository, Mockito.never())
                .save(Mockito.any(Categoria.class));
    }

    @Test
    void guardarCategoria_debeRechazarNombreNulo() {

        Categoria categoria = new Categoria();
        categoria.setNombre(null);

        IllegalArgumentException error = assertThrows(
                IllegalArgumentException.class,
                () -> categoriaService.guardarCategoria(categoria)
        );

        assertEquals("El nombre de la categoría es obligatorio", error.getMessage());

        Mockito.verify(categoriaRepository, Mockito.never())
                .save(Mockito.any(Categoria.class));
    }

    @Test
    void guardarCategoria_debeRechazarNombreMuyLargo() {

        Categoria categoria = new Categoria();
        categoria.setNombre("a".repeat(256));

        IllegalArgumentException error = assertThrows(
                IllegalArgumentException.class,
                () -> categoriaService.guardarCategoria(categoria)
        );

        assertEquals("El nombre debe tener como máximo 255 caracteres", error.getMessage());

        Mockito.verify(categoriaRepository, Mockito.never())
                .save(Mockito.any(Categoria.class));
    }

    @Test
    void guardarCategoria_debeLimpiarElNombreAntesDeGuardar() {

        Categoria categoria = new Categoria();
        categoria.setId(99L);
        categoria.setNombre("  Herramientas   eléctricas ");

        Mockito.when(categoriaRepository.save(categoria))
                .thenReturn(categoria);

        Categoria guardada = categoriaService.guardarCategoria(categoria);

        assertEquals("Herramientas eléctricas", guardada.getNombre());

        // El id que envió el cliente se ignora: siempre se crea una categoría nueva
        assertNull(guardada.getId());

        Mockito.verify(categoriaRepository).save(categoria);
    }
}

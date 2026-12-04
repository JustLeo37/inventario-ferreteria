
import { DecimalPipe } from '@angular/common';

import {
  ChangeDetectorRef,
  Component,
  inject,
  OnInit
} from '@angular/core';

import {
  FormBuilder,
  ReactiveFormsModule,
  Validators
} from '@angular/forms';

import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatIconModule } from '@angular/material/icon';
import { RouterLink } from '@angular/router';

import {
  CategoriasService,
  Categoria,
  ProductoCategoria
} from '../../../../core/services/categorias';

@Component({
  selector: 'app-categorias',
  standalone: true,
  imports: [
    DecimalPipe,
    ReactiveFormsModule,
    MatButtonModule,
    MatFormFieldModule,
    MatInputModule,
    MatIconModule,
    RouterLink
  ],
  templateUrl: './categorias.html',
  styleUrl: './categorias.scss'
})
export class Categorias implements OnInit {

  private readonly fb = inject(FormBuilder);
  private readonly cdr = inject(ChangeDetectorRef);
  private readonly categoriasService = inject(CategoriasService);

  categorias: Categoria[] = [];

  username = 'Usuario';
  rol = 'USER';

  cargando = false;
  guardando = false;
  mostrarFormulario = false;

  mensaje = '';
  error = '';

  // Edición de categorías
  categoriaEnEdicionId: number | null = null;

  // Productos de la categoría seleccionada
  categoriaSeleccionadaId: number | null = null;
  productosCategoria: ProductoCategoria[] = [];
  cargandoProductos = false;
  errorProductos = '';

  formulario = this.fb.nonNullable.group({
    nombre: ['', Validators.required]
  });

  ngOnInit(): void {

    this.username =
      this.obtenerDato('sigef_username') ?? 'Usuario';

    this.rol =
      this.obtenerDato('sigef_rol') ?? 'USER';

    this.cargarCategorias();
  }

  private obtenerDato(clave: string): string | null {
    return sessionStorage.getItem(clave)
      ?? localStorage.getItem(clave);
  }

  // ---------- CARGAR CATEGORÍAS ----------

  cargarCategorias(): void {

    this.cargando = true;
    this.error = '';

    this.cdr.markForCheck();

    this.categoriasService.listarCategorias().subscribe({

      next: (respuesta) => {

        this.categorias = respuesta;
        this.cargando = false;

        this.cdr.markForCheck();
      },

      error: () => {

        this.error = 'No se pudieron cargar las categorías.';
        this.cargando = false;

        this.cdr.markForCheck();
      }

    });
  }

  // ---------- NUEVA CATEGORÍA ----------

  nuevaCategoria(): void {

    this.categoriaEnEdicionId = null;

    this.formulario.reset({
      nombre: ''
    });

    this.mensaje = '';
    this.error = '';

    this.mostrarFormulario = true;

    this.cdr.markForCheck();
  }

  // ---------- EDITAR CATEGORÍA ----------

  editarCategoria(categoria: Categoria): void {

    if (this.rol !== 'ADMIN') {
      this.error = 'No tienes permisos para editar categorías.';
      return;
    }

    this.mensaje = '';
    this.error = '';

    this.categoriaEnEdicionId = categoria.id;

    this.formulario.reset({
      nombre: categoria.nombre
    });

    this.mostrarFormulario = true;

    this.cdr.markForCheck();
  }

  // ---------- CANCELAR FORMULARIO ----------

  cancelarFormulario(): void {

    this.mostrarFormulario = false;
    this.categoriaEnEdicionId = null;

    this.formulario.reset({
      nombre: ''
    });

    this.cdr.markForCheck();
  }

  // ---------- REGISTRAR O ACTUALIZAR ----------

  guardarCategoria(): void {

    if (this.rol !== 'ADMIN') {

      this.error = 'No tienes permisos para realizar esta operación.';
      return;
    }

    if (this.formulario.invalid) {

      this.formulario.markAllAsTouched();
      return;
    }

    const nombre = this.formulario.getRawValue().nombre.trim();

    if (!nombre) {

      this.formulario.controls.nombre.setErrors({
        required: true
      });

      this.formulario.markAllAsTouched();
      return;
    }

    const idEnEdicion = this.categoriaEnEdicionId;
    const estabaEditando = idEnEdicion !== null;

    this.guardando = true;
    this.error = '';
    this.mensaje = '';

    this.cdr.markForCheck();

    const solicitud = estabaEditando
      ? this.categoriasService.actualizarCategoria(
          idEnEdicion!,
          nombre
        )
      : this.categoriasService.registrarCategoria(nombre);

    solicitud.subscribe({

      next: (respuesta) => {

        this.mensaje = estabaEditando
          ? `Categoría "${respuesta.nombre}" actualizada correctamente.`
          : `Categoría "${respuesta.nombre}" registrada correctamente.`;

        this.guardando = false;
        this.mostrarFormulario = false;
        this.categoriaEnEdicionId = null;

        this.formulario.reset({
          nombre: ''
        });

        this.cdr.markForCheck();

        this.cargarCategorias();
      },

      error: (respuesta) => {

        this.guardando = false;

        if (respuesta.status === 403) {

          this.error = 'No tienes permisos para realizar esta operación.';

        } else if (respuesta.status === 409) {

          this.error =
            respuesta.error?.mensaje ??
            'Ya existe una categoría con ese nombre.';

        } else if (respuesta.status === 400) {

          this.error = 'El nombre de la categoría no es válido.';

        } else if (respuesta.status === 404) {

          this.error = 'La categoría que intentas modificar no existe.';

        } else {

          this.error = 'No se pudo guardar la categoría.';

        }

        this.cdr.markForCheck();
      }

    });
  }

  // ---------- ELIMINAR CATEGORÍA ----------

  confirmarEliminarCategoria(categoria: Categoria): void {

    if (this.rol !== 'ADMIN') {

      this.error = 'No tienes permisos para eliminar categorías.';
      return;
    }

    const confirmar = window.confirm(
      `¿Estás seguro de eliminar la categoría "${categoria.nombre}"?`
    );

    if (!confirmar) {
      return;
    }

    this.error = '';
    this.mensaje = '';

    this.cdr.markForCheck();

    this.categoriasService.eliminarCategoria(categoria.id).subscribe({

      next: () => {

        this.mensaje =
          `Categoría "${categoria.nombre}" eliminada correctamente.`;

        if (this.categoriaSeleccionadaId === categoria.id) {
          this.cerrarProductosCategoria();
        }

        this.cdr.markForCheck();

        this.cargarCategorias();
      },

      error: (respuesta) => {

        if (respuesta.status === 409) {

          this.error =
            respuesta.error?.mensaje ??
            'No se puede eliminar esta categoría porque tiene productos asociados.';

        } else if (respuesta.status === 403) {

          this.error = 'No tienes permisos para eliminar categorías.';

        } else if (respuesta.status === 404) {

          this.error = 'La categoría que intentas eliminar no existe.';

        } else {

          this.error = 'No se pudo eliminar la categoría.';

        }

        this.cdr.markForCheck();
      }

    });
  }

  // ---------- MOSTRAR PRODUCTOS DE UNA CATEGORÍA ----------

  mostrarProductosCategoria(categoria: Categoria): void {

    // Si se vuelve a pulsar la misma categoría, se cierra.
    if (this.categoriaSeleccionadaId === categoria.id) {

      this.cerrarProductosCategoria();
      return;
    }

    this.categoriaSeleccionadaId = categoria.id;

    this.productosCategoria = [];
    this.errorProductos = '';
    this.cargandoProductos = true;

    this.cdr.markForCheck();

    this.categoriasService
      .listarProductosPorCategoria(categoria.id)
      .subscribe({

        next: (respuesta) => {

          // Evita mostrar la respuesta de otra categoría
          // si el usuario seleccionó una diferente.
          if (this.categoriaSeleccionadaId !== categoria.id) {
            return;
          }

          this.productosCategoria = respuesta;
          this.cargandoProductos = false;

          this.cdr.markForCheck();
        },

        error: () => {

          if (this.categoriaSeleccionadaId !== categoria.id) {
            return;
          }

          this.errorProductos =
            'No se pudieron cargar los productos de esta categoría.';

          this.cargandoProductos = false;

          this.cdr.markForCheck();
        }

      });
  }

  // ---------- CERRAR PRODUCTOS ----------

  cerrarProductosCategoria(): void {

    this.categoriaSeleccionadaId = null;
    this.productosCategoria = [];
    this.cargandoProductos = false;
    this.errorProductos = '';

    this.cdr.markForCheck();
  }

}

import { RouterLink } from '@angular/router';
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
import { MatSelectModule } from '@angular/material/select';

import {
  ProductosService,
  Producto
} from '../../../../core/services/productos';

import {
  CategoriasService,
  Categoria
} from '../../../../core/services/categorias';

@Component({
  
  selector: 'app-productos',
  standalone: true,
  imports: [
    ReactiveFormsModule,
    MatButtonModule,
    MatFormFieldModule,
    MatInputModule,
    MatIconModule,
    MatSelectModule,
    RouterLink
  ],
  templateUrl: './productos.html',
  styleUrl: './productos.scss'
})
export class Productos implements OnInit {

  private readonly fb = inject(FormBuilder);
  private readonly cdr = inject(ChangeDetectorRef);

  private readonly productosService = inject(ProductosService);
  private readonly categoriasService = inject(CategoriasService);

  productos: Producto[] = [];
  productosFiltrados: Producto[] = [];
  categorias: Categoria[] = [];

  username = 'Usuario';
  rol = 'USER';

  cargando = false;
  mostrarFormulario = false;

  mensaje = '';
  error = '';

  terminoBusqueda = '';
  categoriaSeleccionada: number | null = null;

  productoEnEdicionId: number | null = null;

  formulario = this.fb.nonNullable.group({
    nombre: ['', Validators.required],
    marca: ['', Validators.required],
    precio: [0, [Validators.required, Validators.min(0)]],
    stock: [0, [Validators.required, Validators.min(0)]],
    categoriaId: [0, [Validators.required, Validators.min(1)]]
  });

  ngOnInit(): void {

    this.username =
      this.obtenerDato('sigef_username') ?? 'Usuario';

    this.rol =
      this.obtenerDato('sigef_rol') ?? 'USER';

    this.cargarProductos();
    this.cargarCategorias();
  }

  private obtenerDato(clave: string): string | null {
    return sessionStorage.getItem(clave)
      ?? localStorage.getItem(clave);
  }

  // ---------- CARGAR PRODUCTOS ----------

  cargarProductos(): void {

    this.cargando = true;
    this.error = '';

    this.cdr.markForCheck();

    this.productosService.listarProductos().subscribe({

      next: (respuesta) => {

        this.productos = respuesta;

        this.aplicarFiltros();

        this.cargando = false;

        this.cdr.markForCheck();
      },

      error: () => {

        this.error = 'No se pudieron cargar los productos.';

        this.cargando = false;

        this.cdr.markForCheck();
      }

    });
  }

  // ---------- CARGAR CATEGORÍAS ----------

  cargarCategorias(): void {

    this.categoriasService.listarCategorias().subscribe({

      next: (respuesta) => {

        this.categorias = respuesta;

        this.cdr.markForCheck();
      },

      error: () => {

        this.error = 'No se pudieron cargar las categorías.';

        this.cdr.markForCheck();
      }

    });
  }

  // ---------- FILTROS ----------

  aplicarFiltros(): void {

    const busqueda = this.terminoBusqueda
      .trim()
      .toLowerCase();

    this.productosFiltrados = this.productos.filter(producto => {

      const coincideNombre =
        producto.nombre.toLowerCase().includes(busqueda);

      const coincideCategoria =
        this.categoriaSeleccionada === null ||
        producto.categoriaRelacionada?.id === this.categoriaSeleccionada;

      return coincideNombre && coincideCategoria;

    });
  }

  actualizarBusqueda(event: Event): void {

    this.terminoBusqueda =
      (event.target as HTMLInputElement).value;

    this.aplicarFiltros();
  }

  cambiarCategoria(event: Event): void {

    const valor = (event.target as HTMLSelectElement).value;

    this.categoriaSeleccionada =
      valor ? Number(valor) : null;

    this.aplicarFiltros();
  }

  // ---------- REGISTRAR PRODUCTO ----------

  nuevoProducto(): void {

    this.productoEnEdicionId = null;

    this.formulario.reset({
      nombre: '',
      marca: '',
      precio: 0,
      stock: 0,
      categoriaId: 0
    });

    this.mensaje = '';
    this.error = '';

    this.mostrarFormulario = true;
  }

  // ---------- EDITAR PRODUCTO ----------

  editarProducto(producto: Producto): void {

    if (this.rol !== 'ADMIN' || producto.id === undefined) {
      return;
    }

    this.productoEnEdicionId = producto.id;

    this.formulario.reset({

      nombre: producto.nombre,
      marca: producto.marca,
      precio: producto.precio,
      stock: producto.stock,
      categoriaId: producto.categoriaRelacionada?.id ?? 0

    });

    this.mensaje = '';
    this.error = '';

    this.mostrarFormulario = true;
  }

  // ---------- CANCELAR FORMULARIO ----------

  cancelarFormulario(): void {

    this.mostrarFormulario = false;

    this.productoEnEdicionId = null;

    this.formulario.reset({

      nombre: '',
      marca: '',
      precio: 0,
      stock: 0,
      categoriaId: 0

    });
  }

  // ---------- GUARDAR PRODUCTO ----------

  guardarProducto(): void {

    if (this.rol !== 'ADMIN') {

      this.error = 'No tienes permisos para realizar esta operación.';

      return;
    }

    if (this.formulario.invalid) {

      this.formulario.markAllAsTouched();

      return;
    }

    const datos = this.formulario.getRawValue();

    const producto: Producto = {

      nombre: datos.nombre.trim(),
      marca: datos.marca.trim(),
      precio: datos.precio,
      stock: datos.stock,

      categoriaRelacionada: {
        id: datos.categoriaId
      }

    };

    // Guardamos el ID antes de ejecutar la petición.

    const idEnEdicion = this.productoEnEdicionId;

    const solicitud = idEnEdicion !== null

      ? this.productosService.actualizarProducto(
          idEnEdicion,
          producto
        )

      : this.productosService.registrarProducto(producto);

    solicitud.subscribe({

      next: () => {

        this.mensaje = idEnEdicion !== null
          ? 'Producto actualizado correctamente.'
          : 'Producto registrado correctamente.';

        this.mostrarFormulario = false;

        this.productoEnEdicionId = null;

        this.cdr.markForCheck();

        this.cargarProductos();
      },

      error: (respuesta) => {

        if (respuesta.status === 403) {

          this.error = 'No tienes permisos para esta operación.';

        } else {

          this.error = 'No se pudo guardar el producto. Verifica los datos.';

        }

        this.cdr.markForCheck();
      }

    });
  }

  // ---------- DESACTIVAR PRODUCTO ----------

  desactivarProducto(producto: Producto): void {

    if (this.rol !== 'ADMIN' || producto.id === undefined) {
      return;
    }

    const confirmar = window.confirm(
      `¿Deseas desactivar el producto "${producto.nombre}"?`
    );

    if (!confirmar) {
      return;
    }

    this.productosService.desactivarProducto(producto.id).subscribe({

      next: () => {

        this.mensaje = 'Producto desactivado correctamente.';

        this.cdr.markForCheck();

        this.cargarProductos();
      },

      error: (respuesta) => {

        this.error = respuesta.status === 403

          ? 'No tienes permisos para desactivar productos.'

          : 'No se pudo desactivar el producto.';

        this.cdr.markForCheck();
      }

    });
  }

  // ---------- OBTENER CATEGORÍA ----------

  obtenerCategoria(producto: Producto): string {

    return producto.categoria
      || producto.categoriaRelacionada?.nombre
      || 'Sin categoría';

  }

}

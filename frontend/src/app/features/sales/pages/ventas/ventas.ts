
import {
  ChangeDetectorRef,
  Component,
  OnInit,
  inject
} from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { forkJoin } from 'rxjs';

import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { MatIconModule } from '@angular/material/icon';
import { RouterLink } from '@angular/router';

import {
  ProductosService,
  Producto
} from '../../../../core/services/productos';

import {
  VentasService,
  VentaItemRequest,
  VentaResponse,
  ProductoMasVendido,
  VentasPorVendedor
} from '../../../../core/services/ventas';

// Representa un producto agregado a la venta actual.
interface ItemVenta {
  productoId: number;
  nombre: string;
  marca: string;
  precio: number;
  cantidad: number;
  stockDisponible: number;
  subtotal: number;
}

@Component({
  selector: 'app-ventas',
  standalone: true,
  imports: [
    CommonModule,
    FormsModule,
    MatButtonModule,
    MatFormFieldModule,
    MatInputModule,
    MatSelectModule,
    MatIconModule,
    RouterLink
  ],
  templateUrl: './ventas.html',
  styleUrl: './ventas.scss'
})
export class Ventas implements OnInit {

  private readonly cdr = inject(ChangeDetectorRef);
  private readonly productosService = inject(ProductosService);
  private readonly ventasService = inject(VentasService);

  // Información del usuario autenticado.
  username = 'Usuario';
  rol = 'USER';

  // Productos disponibles.
  productos: Producto[] = [];
  cargandoProductos = false;
  errorProductos = '';

  // Carrito de la venta actual.
  itemsVenta: ItemVenta[] = [];
  productoSeleccionadoId: number | null = null;
  cantidadSeleccionada = 1;

  guardandoVenta = false;
  mensaje = '';
  error = '';

  // Historial de ventas.
  ventas: VentaResponse[] = [];
  cargandoVentas = false;
  errorVentas = '';

  paginaActual = 0;
  tamanioPagina = 5;
  totalElementos = 0;
  totalPaginas = 0;

  // Detalle de una venta seleccionada.
  ventaSeleccionadaId: number | null = null;

  // Filtro por fechas.
  fechaDesde = '';
  fechaHasta = '';
  filtroFechasActivo = false;

  // Reportes exclusivos del ADMIN.
  productosMasVendidos: ProductoMasVendido[] = [];
  ventasPorVendedor: VentasPorVendedor[] = [];
  cargandoReportes = false;
  errorReportes = '';

  ngOnInit(): void {
    this.username = this.obtenerDato('sigef_username') ?? 'Usuario';
    this.rol = this.obtenerDato('sigef_rol') ?? 'USER';

    this.cargarProductos();
    this.cargarVentas(0);

    if (this.rol === 'ADMIN') {
      this.cargarReportes();
    }
  }

  // Obtiene información guardada durante el inicio de sesión.
  private obtenerDato(clave: string): string | null {
    return sessionStorage.getItem(clave)
      ?? localStorage.getItem(clave);
  }

  // ---------- PRODUCTOS ----------

  cargarProductos(): void {
    this.cargandoProductos = true;
    this.errorProductos = '';
    this.cdr.markForCheck();

    this.productosService.listarProductos().subscribe({
      next: (respuesta) => {
        this.productos = respuesta.filter(
          producto => producto.activo !== false
        );

        this.cargandoProductos = false;
        this.cdr.markForCheck();
      },
      error: () => {
        this.errorProductos = 'No se pudieron cargar los productos del inventario.';
        this.cargandoProductos = false;
        this.cdr.markForCheck();
      }
    });
  }

  // ---------- CARRITO DE VENTA ----------

  get totalVenta(): number {
    return this.itemsVenta.reduce(
      (total, item) => total + item.subtotal,
      0
    );
  }

  agregarProducto(): void {
    this.mensaje = '';
    this.error = '';

    if (this.productoSeleccionadoId === null) {
      this.error = 'Selecciona un producto para agregarlo a la venta.';
      return;
    }

    const producto = this.productos.find(
      p => p.id === this.productoSeleccionadoId
    );

    if (!producto || producto.id === undefined) {
      this.error = 'No se encontró el producto seleccionado.';
      return;
    }

    const cantidad = Number(this.cantidadSeleccionada);

    if (!Number.isInteger(cantidad) || cantidad < 1) {
      this.error = 'La cantidad debe ser un número entero mayor que cero.';
      return;
    }

    if (producto.stock <= 0) {
      this.error = `El producto "${producto.nombre}" no tiene stock disponible.`;
      return;
    }

    const existente = this.itemsVenta.find(
      item => item.productoId === producto.id
    );

    const cantidadTotal = existente
      ? existente.cantidad + cantidad
      : cantidad;

    if (cantidadTotal > producto.stock) {
      this.error =
        `Stock insuficiente para "${producto.nombre}". ` +
        `Disponible: ${producto.stock}.`;
      return;
    }

    if (existente) {
      existente.cantidad = cantidadTotal;
      existente.subtotal = existente.precio * existente.cantidad;
    } else {
      const precio = Number(producto.precio) || 0;

      this.itemsVenta.push({
        productoId: producto.id,
        nombre: producto.nombre,
        marca: producto.marca,
        precio,
        cantidad,
        stockDisponible: producto.stock,
        subtotal: precio * cantidad
      });
    }

    this.productoSeleccionadoId = null;
    this.cantidadSeleccionada = 1;

    this.cdr.markForCheck();
  }

  quitarProducto(productoId: number): void {
    this.itemsVenta = this.itemsVenta.filter(
      item => item.productoId !== productoId
    );

    this.error = '';
    this.cdr.markForCheck();
  }

  incrementarCantidad(item: ItemVenta): void {
    this.error = '';

    if (item.cantidad >= item.stockDisponible) {
      this.error =
        `No hay más stock disponible para "${item.nombre}".`;
      return;
    }

    item.cantidad++;
    item.subtotal = item.precio * item.cantidad;

    this.cdr.markForCheck();
  }

  disminuirCantidad(item: ItemVenta): void {
    if (item.cantidad <= 1) {
      return;
    }

    item.cantidad--;
    item.subtotal = item.precio * item.cantidad;

    this.error = '';
    this.cdr.markForCheck();
  }

  // ---------- REGISTRAR VENTA ----------

  registrarVenta(): void {
    this.mensaje = '';
    this.error = '';

    if (this.itemsVenta.length === 0) {
      this.error = 'Agrega al menos un producto antes de registrar la venta.';
      return;
    }

    const items: VentaItemRequest[] = this.itemsVenta.map(item => ({
      productoId: item.productoId,
      cantidad: item.cantidad
    }));

    this.guardandoVenta = true;
    this.cdr.markForCheck();

    this.ventasService.registrarVenta(items).subscribe({
      next: (respuesta) => {
        this.mensaje =
          `¡Venta #${respuesta.id} registrada correctamente!`;

        this.itemsVenta = [];
        this.productoSeleccionadoId = null;
        this.cantidadSeleccionada = 1;
        this.guardandoVenta = false;

        this.cargarProductos();
        this.cargarVentas(0);

        if (this.rol === 'ADMIN') {
          this.cargarReportes();
        }

        this.cdr.markForCheck();
      },
      error: (respuesta) => {
        this.error = this.obtenerMensajeError(
          respuesta,
          'No se pudo registrar la venta.'
        );

        this.guardandoVenta = false;
        this.cdr.markForCheck();
      }
    });
  }

  private obtenerMensajeError(
    respuesta: any,
    mensajePredeterminado: string
  ): string {
    return respuesta?.error?.message
      ?? respuesta?.error?.mensaje
      ?? respuesta?.error?.detail
      ?? mensajePredeterminado;
  }

  // ---------- HISTORIAL DE VENTAS ----------

  cargarVentas(pagina: number = 0): void {
    this.cargandoVentas = true;
    this.errorVentas = '';
    this.filtroFechasActivo = false;
    this.ventaSeleccionadaId = null;
    this.cdr.markForCheck();

    this.ventasService.listarVentas(
      pagina,
      this.tamanioPagina
    ).subscribe({
      next: (respuesta) => {
        this.ventas = respuesta.contenido;
        this.paginaActual = respuesta.pagina;
        this.tamanioPagina = respuesta.tamanio;
        this.totalElementos = respuesta.totalElementos;
        this.totalPaginas = respuesta.totalPaginas;

        this.cargandoVentas = false;
        this.cdr.markForCheck();
      },
      error: () => {
        this.errorVentas = 'No se pudo cargar el historial de ventas.';
        this.cargandoVentas = false;
        this.cdr.markForCheck();
      }
    });
  }

  cambiarPagina(pagina: number): void {
    if (pagina < 0 || pagina >= this.totalPaginas) {
      return;
    }

    this.cargarVentas(pagina);
  }

  // Mostrar u ocultar el detalle de una venta.
  mostrarDetalle(venta: VentaResponse): void {
    this.ventaSeleccionadaId =
      this.ventaSeleccionadaId === venta.id
        ? null
        : venta.id;

    this.cdr.markForCheck();
  }

  // =====================================================
  // NUEVO: ELIMINAR VENTA (SOLO ADMIN)
  // =====================================================

  eliminarVenta(venta: VentaResponse): void {
    if (this.rol !== 'ADMIN') {
      return;
    }

    const confirmado = window.confirm(
      `¿Eliminar permanentemente la venta #${venta.id}?\n\n` +
      'Se eliminarán la venta y sus detalles del historial. ' +
      'El stock de los productos NO se modificará ni se repondrá.'
    );

    if (!confirmado) {
      return;
    }

    const estabaFiltrandoPorFechas = this.filtroFechasActivo;
    const paginaActual = this.paginaActual;
    const debeRetrocederPagina =
      this.ventas.length === 1 && paginaActual > 0;

    this.errorVentas = '';
    this.cargandoVentas = true;
    this.cdr.markForCheck();

    this.ventasService.eliminarVenta(venta.id).subscribe({
      next: () => {
        this.ventaSeleccionadaId = null;

        if (estabaFiltrandoPorFechas) {
          this.buscarPorFechas();
        } else {
          this.cargarVentas(
            debeRetrocederPagina ? paginaActual - 1 : paginaActual
          );
        }

        this.cargarReportes();
      },
      error: (respuesta) => {
        this.errorVentas = this.obtenerMensajeError(
          respuesta,
          'No se pudo eliminar la venta.'
        );

        this.cargandoVentas = false;
        this.cdr.markForCheck();
      }
    });
  }

  // ---------- FILTRO POR FECHAS ----------

  buscarPorFechas(): void {
    this.errorVentas = '';
    this.ventaSeleccionadaId = null;

    if (!this.fechaDesde || !this.fechaHasta) {
      this.errorVentas = 'Selecciona una fecha inicial y una fecha final.';
      return;
    }

    if (this.fechaDesde > this.fechaHasta) {
      this.errorVentas =
        'La fecha inicial no puede ser posterior a la fecha final.';
      return;
    }

    this.cargandoVentas = true;
    this.cdr.markForCheck();

    this.ventasService.buscarPorFechas(
      this.fechaDesde,
      this.fechaHasta
    ).subscribe({
      next: (respuesta) => {
        this.ventas = respuesta;
        this.filtroFechasActivo = true;

        this.paginaActual = 0;
        this.totalElementos = respuesta.length;
        this.totalPaginas = respuesta.length > 0 ? 1 : 0;

        this.cargandoVentas = false;
        this.cdr.markForCheck();
      },
      error: (respuesta) => {
        this.errorVentas = this.obtenerMensajeError(
          respuesta,
          'No se pudieron consultar las ventas del período seleccionado.'
        );

        this.cargandoVentas = false;
        this.cdr.markForCheck();
      }
    });
  }

  limpiarFiltroFechas(): void {
    this.fechaDesde = '';
    this.fechaHasta = '';
    this.cargarVentas(0);
  }

  // ---------- REPORTES ----------

  cargarReportes(): void {
    if (this.rol !== 'ADMIN') {
      return;
    }

    this.cargandoReportes = true;
    this.errorReportes = '';
    this.cdr.markForCheck();

    forkJoin({
      masVendidos: this.ventasService.obtenerProductosMasVendidos(5),
      porVendedor: this.ventasService.obtenerVentasPorVendedor()
    }).subscribe({
      next: (respuesta) => {
        this.productosMasVendidos = respuesta.masVendidos;
        this.ventasPorVendedor = respuesta.porVendedor;

        this.cargandoReportes = false;
        this.cdr.markForCheck();
      },
      error: () => {
        this.errorReportes = 'No se pudieron cargar los reportes de ventas.';
        this.cargandoReportes = false;
        this.cdr.markForCheck();
      }
    });
  }

}

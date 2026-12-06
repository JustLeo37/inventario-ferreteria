
import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';

// Producto y cantidad enviados al registrar una venta.
export interface VentaItemRequest {
  productoId: number;
  cantidad: number;
}

// Detalle de un producto dentro de una venta.
export interface DetalleVentaResponse {
  producto: string;
  cantidad: number;
  precioUnitario: number;
  subtotal: number;
}

// Respuesta de una venta.
export interface VentaResponse {
  id: number;
  fecha: string;
  vendedor: string;
  total: number;
  detalles: DetalleVentaResponse[];
}

// Respuesta paginada del historial.
export interface PaginaResponse<T> {
  contenido: T[];
  pagina: number;
  tamanio: number;
  totalElementos: number;
  totalPaginas: number;
}

// Reporte de productos más vendidos.
export interface ProductoMasVendido {
  producto: string;
  cantidadVendida: number;
}

// Reporte de ventas por vendedor.
export interface VentasPorVendedor {
  vendedor: string;
  cantidadVentas: number;
  totalVendido: number;
}

@Injectable({
  providedIn: 'root'
})
export class VentasService {

  private readonly http = inject(HttpClient);
  private readonly apiUrl = 'https://inventario-ferreteria-j8gf.onrender.com/api/ventas';

  // Registrar una venta.
  registrarVenta(
    items: VentaItemRequest[]
  ): Observable<VentaResponse> {
    return this.http.post<VentaResponse>(
      this.apiUrl,
      items
    );
  }

  // Consultar historial de ventas paginado.
  listarVentas(
    pagina: number = 0,
    tamanio: number = 5
  ): Observable<PaginaResponse<VentaResponse>> {
    return this.http.get<PaginaResponse<VentaResponse>>(
      this.apiUrl,
      {
        params: {
          pagina: pagina.toString(),
          tamanio: tamanio.toString()
        }
      }
    );
  }

  // Consultar una venta por su identificador.
  buscarPorId(id: number): Observable<VentaResponse> {
    return this.http.get<VentaResponse>(
      `${this.apiUrl}/${id}`
    );
  }

  // Consultar ventas entre dos fechas.
  buscarPorFechas(
    desde: string,
    hasta: string
  ): Observable<VentaResponse[]> {
    return this.http.get<VentaResponse[]>(
      `${this.apiUrl}/por-fechas`,
      {
        params: { desde, hasta }
      }
    );
  }

  // Consultar el ranking de productos más vendidos.
  obtenerProductosMasVendidos(
    limite: number = 5
  ): Observable<ProductoMasVendido[]> {
    return this.http.get<ProductoMasVendido[]>(
      `${this.apiUrl}/reportes/mas-vendidos`,
      {
        params: { limite: limite.toString() }
      }
    );
  }

  // Consultar el total vendido por vendedor.
  obtenerVentasPorVendedor(): Observable<VentasPorVendedor[]> {
    return this.http.get<VentasPorVendedor[]>(
      `${this.apiUrl}/reportes/por-vendedor`
    );
  }
  
  eliminarVenta(id: number): Observable<void> {
  return this.http.delete<void>(`${this.apiUrl}/${id}`);
}
}

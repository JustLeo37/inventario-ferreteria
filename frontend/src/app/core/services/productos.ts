
import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';

// Representa la categoría relacionada con un producto.
export interface CategoriaRelacionada {
  id: number;
  nombre?: string;
}

// Representa un producto del inventario.
export interface Producto {
  id?: number;
  nombre: string;
  categoria?: string;
  marca: string;
  precio: number;
  stock: number;
  activo?: boolean;
  categoriaRelacionada?: CategoriaRelacionada;
  createdBy?: string;
  createdDate?: string;
}

// Respuesta del endpoint de valor del inventario.
export interface ValorInventario {
  valorTotal: number;
}

@Injectable({
  providedIn: 'root'
})
export class ProductosService {

  private readonly http = inject(HttpClient);
  private readonly apiUrl = 'https://inventario-ferreteria-j8gf.onrender.com/api/productos';

  // Listar todos los productos.
  listarProductos(): Observable<Producto[]> {
    return this.http.get<Producto[]>(this.apiUrl);
  }

  // Buscar un producto por su identificador.
  buscarPorId(id: number): Observable<Producto> {
    return this.http.get<Producto>(`${this.apiUrl}/${id}`);
  }

  // Buscar productos por nombre.
  buscarPorNombre(nombre: string): Observable<Producto[]> {
    return this.http.get<Producto[]>(
      `${this.apiUrl}/buscar`,
      { params: { nombre } }
    );
  }

  // Filtrar productos por categoría.
  buscarPorCategoria(nombre: string): Observable<Producto[]> {
    return this.http.get<Producto[]>(
      `${this.apiUrl}/categoria/${encodeURIComponent(nombre)}`
    );
  }

  // Consultar productos con stock bajo.
  listarStockBajo(umbral: number = 5): Observable<Producto[]> {
    return this.http.get<Producto[]>(
      `${this.apiUrl}/stock-bajo`,
      { params: { umbral: umbral.toString() } }
    );
  }

  // Consultar el valor total del inventario.
  obtenerValorInventario(): Observable<ValorInventario> {
    return this.http.get<ValorInventario>(
      `${this.apiUrl}/valor-inventario`
    );
  }

  // Registrar un producto nuevo.
  registrarProducto(producto: Producto): Observable<Producto> {
    return this.http.post<Producto>(this.apiUrl, producto);
  }

  // Actualizar un producto existente.
  actualizarProducto(
    id: number,
    producto: Producto
  ): Observable<Producto> {
    return this.http.put<Producto>(
      `${this.apiUrl}/${id}`,
      producto
    );
  }

  // Desactivar un producto (borrado lógico).
  desactivarProducto(id: number): Observable<void> {
    return this.http.delete<void>(`${this.apiUrl}/${id}`);
  }
}

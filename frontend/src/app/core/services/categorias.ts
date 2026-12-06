
import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';

// Representa una categoría del sistema.
export interface Categoria {
  id: number;
  nombre: string;
}

// Representa un producto asociado a una categoría.
export interface ProductoCategoria {
  id: number;
  nombre: string;
  categoria: string;
  marca: string;
  precio: number;
  stock: number;
  activo: boolean;
}

@Injectable({
  providedIn: 'root'
})
export class CategoriasService {

  private readonly http = inject(HttpClient);
  private readonly apiUrl = 'https://inventario-ferreteria-j8gf.onrender.com/api/categorias';

  // Obtener todas las categorías.
  listarCategorias(): Observable<Categoria[]> {
    return this.http.get<Categoria[]>(this.apiUrl);
  }

  // Registrar una nueva categoría.
  registrarCategoria(nombre: string): Observable<Categoria> {
    return this.http.post<Categoria>(
      this.apiUrl,
      { nombre }
    );
  }

  // Modificar una categoría existente.
  actualizarCategoria(
    id: number,
    nombre: string
  ): Observable<Categoria> {
    return this.http.put<Categoria>(
      `${this.apiUrl}/${id}`,
      { nombre }
    );
  }

  // Eliminar una categoría.
  eliminarCategoria(id: number): Observable<void> {
    return this.http.delete<void>(
      `${this.apiUrl}/${id}`
    );
  }

  // Obtener los productos activos de una categoría.
  listarProductosPorCategoria(
    id: number
  ): Observable<ProductoCategoria[]> {
    return this.http.get<ProductoCategoria[]>(
      `${this.apiUrl}/${id}/productos`
    );
  }
}

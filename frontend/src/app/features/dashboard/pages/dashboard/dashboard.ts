
import {
  Component,
  inject,
  OnInit,
  ChangeDetectorRef
} from '@angular/core';

import { Router, RouterLink } from '@angular/router';
import { HttpClient } from '@angular/common/http';
import { forkJoin, of } from 'rxjs';
import { catchError } from 'rxjs/operators';

import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';

interface PaginaDashboard<T> {
  contenido: T[];
  pagina: number;
  tamanio: number;
  totalElementos: number;
  totalPaginas: number;
}

@Component({
  selector: 'app-dashboard',
  standalone: true,
  imports: [
    MatButtonModule,
    MatIconModule,
    RouterLink
  ],
  templateUrl: './dashboard.html',
  styleUrl: './dashboard.scss'
})
export class Dashboard implements OnInit {

  private readonly router = inject(Router);
  private readonly http = inject(HttpClient);

  // NUEVO: permite actualizar la vista después de las consultas HTTP.
  private readonly cdr = inject(ChangeDetectorRef);

  private readonly apiUrl = 'https://inventario-ferreteria-j8gf.onrender.com/api';

  username = 'Usuario';
  rol = 'USER';

  totalProductos: number | null = null;
  totalVentas: number | null = null;
  totalCategorias: number | null = null;
  alertasInventario: number | null = null;

  cargandoIndicadores = true;
  errorIndicadores = false;

  ngOnInit(): void {
    const token = this.obtenerDato('sigef_token');

    if (!token) {
      void this.router.navigateByUrl('/');
      return;
    }

    this.username =
      this.obtenerDato('sigef_username') ?? 'Usuario';

    this.rol =
      this.obtenerDato('sigef_rol') ?? 'USER';

    this.cargarIndicadores();
  }

  private cargarIndicadores(): void {

    forkJoin({

      productos: this.http
        .get<unknown[]>(`${this.apiUrl}/productos`)
        .pipe(catchError(() => of(null))),

      ventas: this.http
        .get<PaginaDashboard<unknown>>(
          `${this.apiUrl}/ventas?pagina=0&tamanio=1`
        )
        .pipe(catchError(() => of(null))),

      categorias: this.http
        .get<unknown[]>(`${this.apiUrl}/categorias`)
        .pipe(catchError(() => of(null))),

      stockBajo: this.http
        .get<unknown[]>(`${this.apiUrl}/productos/stock-bajo`)
        .pipe(catchError(() => of(null)))

    }).subscribe(resultado => {

      if (resultado.productos !== null) {
        this.totalProductos = resultado.productos.length;
      } else {
        this.errorIndicadores = true;
      }

      if (resultado.ventas !== null) {
        this.totalVentas = resultado.ventas.totalElementos;
      } else {
        this.errorIndicadores = true;
      }

      if (resultado.categorias !== null) {
        this.totalCategorias = resultado.categorias.length;
      } else {
        this.errorIndicadores = true;
      }

      if (resultado.stockBajo !== null) {
        this.alertasInventario = resultado.stockBajo.length;
      } else {
        this.errorIndicadores = true;
      }

      this.cargandoIndicadores = false;

      // NUEVO: notifica a Angular que debe refrescar los indicadores.
      this.cdr.markForCheck();
    });
  }

  private obtenerDato(clave: string): string | null {
    return sessionStorage.getItem(clave)
      ?? localStorage.getItem(clave);
  }

  cerrarSesion(): void {
    const claves = [
      'sigef_token',
      'sigef_username',
      'sigef_rol'
    ];

    claves.forEach(clave => {
      localStorage.removeItem(clave);
      sessionStorage.removeItem(clave);
    });

    void this.router.navigateByUrl('/');
  }
}

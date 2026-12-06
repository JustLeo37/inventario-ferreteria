import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';

// Datos que enviaremos al backend
export interface LoginRequest {
  username: string;
  password: string;
}

// Datos que recibiremos del backend
export interface LoginResponse {
  token: string;
  tipo: string;
  username: string;
  rol: string;
  expiraEnMs: number;
}

@Injectable({
  providedIn: 'root'
})
export class AuthService {

  private readonly http = inject(HttpClient);

  private readonly apiUrl = 'https://inventario-ferreteria-j8gf.onrender.com/api/auth';

  // Iniciar sesión
  login(credentials: LoginRequest): Observable<LoginResponse> {
    return this.http.post<LoginResponse>(
      `${this.apiUrl}/login`,
      credentials
    );
  }
}

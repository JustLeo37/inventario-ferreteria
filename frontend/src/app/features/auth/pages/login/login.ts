import { Router } from '@angular/router';
import { Component, inject } from '@angular/core';
import {
  FormBuilder,
  ReactiveFormsModule,
  Validators
} from '@angular/forms';
import { HttpErrorResponse } from '@angular/common/http';

import { MatCardModule } from '@angular/material/card';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatCheckboxModule } from '@angular/material/checkbox';

import { AuthService } from '../../../../core/services/auth';

@Component({
  selector: 'app-login',
  standalone: true,
  imports: [
    ReactiveFormsModule,
    MatCardModule,
    MatFormFieldModule,
    MatInputModule,
    MatButtonModule,
    MatIconModule,
    MatCheckboxModule
  ],
  templateUrl: './login.html',
  styleUrl: './login.scss'
})
export class Login {

  private readonly fb = inject(FormBuilder);
  private readonly authService = inject(AuthService);

  loginForm = this.fb.nonNullable.group({
    username: ['', Validators.required],
    password: ['', Validators.required],
    remember: [false]
  });

  showPassword = false;
  mensaje = '';

  onSubmit(): void {
    this.mensaje = '';

    if (this.loginForm.invalid) {
      this.loginForm.markAllAsTouched();
      return;
    }

    const { username, password, remember } =
      this.loginForm.getRawValue();

    this.authService.login({ username, password }).subscribe({

      next: (response) => {
        const storage = remember ? localStorage : sessionStorage;
        const otherStorage = remember ? sessionStorage : localStorage;

        const keys = [
          'sigef_token',
          'sigef_username',
          'sigef_rol'
        ];

        keys.forEach(key => otherStorage.removeItem(key));

        storage.setItem('sigef_token', response.token);
        storage.setItem('sigef_username', response.username);
        storage.setItem('sigef_rol', response.rol);
        void this.router.navigateByUrl('/dashboard');

        this.mensaje = `¡Bienvenido, ${response.username}!`;
      },

      error: (error: HttpErrorResponse) => {
        if (error.status === 401) {
          this.mensaje = 'Usuario o contraseña incorrectos.';
        } else if (error.status === 0) {
          this.mensaje = 'No se pudo conectar con el servidor.';
        } else {
          this.mensaje = 'Ocurrió un error al iniciar sesión. Inténtalo nuevamente.';
        }
      }

    });
  }

  togglePasswordVisibility(): void {
    this.showPassword = !this.showPassword;
  }
  private readonly router = inject(Router);
}

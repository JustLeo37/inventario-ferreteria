
import { Routes } from '@angular/router';

import { Login } from './features/auth/pages/login/login';
import { Dashboard } from './features/dashboard/pages/dashboard/dashboard';
import { Productos } from './features/products/pages/productos/productos';
import { Categorias } from './features/categories/pages/categorias/categorias';
import { Ventas } from './features/sales/pages/ventas/ventas';

export const routes: Routes = [
  { path: '', component: Login },
  { path: 'dashboard', component: Dashboard },
  { path: 'productos', component: Productos },
  { path: 'categorias', component: Categorias },
  { path: 'ventas', component: Ventas },
  { path: '**', redirectTo: '' }
];

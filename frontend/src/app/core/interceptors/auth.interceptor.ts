
import { HttpInterceptorFn } from '@angular/common/http';

export const authInterceptor: HttpInterceptorFn = (req, next) => {

  // Comprobar que estamos en el navegador.
  if (typeof window === 'undefined') {
    return next(req);
  }

  const apiUrl = 'https://inventario-ferreteria-j8gf.onrender.com/api/';

  // No modificar solicitudes que no pertenezcan a nuestra API.
  if (!req.url.startsWith(apiUrl)) {
    return next(req);
  }

  // El Login es público y no necesita enviar el token.
  if (req.url === `${apiUrl}auth/login`) {
    return next(req);
  }

  // Recuperar el token de la sesión.
  const token =
    sessionStorage.getItem('sigef_token') ??
    localStorage.getItem('sigef_token');

  // Si no existe un token, continuar sin modificar la solicitud.
  if (!token) {
    return next(req);
  }

  // Adjuntar automáticamente el JWT.
  const requestWithToken = req.clone({
    setHeaders: {
      Authorization: `Bearer ${token}`
    }
  });

  return next(requestWithToken);
};

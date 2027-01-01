import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { Router } from '@angular/router';
import { tap } from 'rxjs';
import { SessionService } from './session.service';

/** The server no longer knows this session: forgets it here too and asks for a new login. */
export const unauthenticatedInterceptor: HttpInterceptorFn = (request, next) => {
  const session = inject(SessionService);
  const router = inject(Router);

  return next(request).pipe(
    tap({
      error: (failure: unknown) => {
        if (failure instanceof HttpErrorResponse && failure.error?.error === 'unauthenticated') {
          session.clear();
          router.navigate(['/login'], { queryParams: { returnUrl: router.url } });
        }
      },
    }),
  );
};

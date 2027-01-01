import { provideHttpClient, withInterceptors } from '@angular/common/http';
import {
  ApplicationConfig,
  inject,
  provideAppInitializer,
  provideBrowserGlobalErrorListeners,
} from '@angular/core';
import { provideRouter, withComponentInputBinding } from '@angular/router';
import { routes } from './app.routes';
import { SessionService } from './core/session.service';
import { unauthenticatedInterceptor } from './core/unauthenticated.interceptor';

export const appConfig: ApplicationConfig = {
  providers: [
    provideBrowserGlobalErrorListeners(),
    provideHttpClient(withInterceptors([unauthenticatedInterceptor])),
    provideRouter(routes, withComponentInputBinding()),
    // The guards need to know who is logged in before the first route. If the server cannot tell, the person
    // starts as a visitor, which shows nothing restricted.
    provideAppInitializer(() =>
      inject(SessionService)
        .load()
        .catch((failure) => console.error('Session could not be loaded', failure)),
    ),
  ],
};

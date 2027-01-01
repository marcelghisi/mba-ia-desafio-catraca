import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { routes } from '../app.routes';
import { Account, SessionService } from '../core/session.service';
import { unauthenticatedInterceptor } from '../core/unauthenticated.interceptor';

/** Opens an address with the real routes, for whoever is given as logged in, against a fake server. */
export async function openPage(url: string, user: Account | null = null) {
  TestBed.configureTestingModule({
    providers: [
      provideRouter(routes),
      provideHttpClient(withInterceptors([unauthenticatedInterceptor])),
      provideHttpClientTesting(),
    ],
  });
  const server = TestBed.inject(HttpTestingController);
  const session = TestBed.inject(SessionService);
  const loading = session.load();
  server
    .expectOne('/api/internal/session')
    .flush(user ? { authenticated: true, user } : { authenticated: false });
  await loading;
  const harness = await RouterTestingHarness.create(url);
  const page = () => harness.routeNativeElement as HTMLElement;

  const settle = async () => {
    for (let turn = 0; turn < 3; turn++) {
      await new Promise((resolve) => setTimeout(resolve));
      await harness.fixture.whenStable();
    }
  };

  return {
    server,
    session,
    harness,
    settle,
    path: () => TestBed.inject(Router).url,
    text: () => page().textContent ?? '',
    errorOf: (field: string) => {
      const described = page().querySelector(`#${field}`)?.getAttribute('aria-describedby');
      return described ? page().querySelector(`#${described}`)?.textContent?.trim() : undefined;
    },
    submit: (values: Record<string, string>) => {
      for (const [field, value] of Object.entries(values)) {
        const input = page().querySelector<HTMLInputElement>(`#${field}`)!;
        input.value = value;
        input.dispatchEvent(new Event('input'));
      }
      page().querySelector('form')!.dispatchEvent(new Event('submit'));
    },
  };
}

import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter, Router, withComponentInputBinding } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { routes } from '../app.routes';
import { Account, SessionService } from '../core/session.service';
import { unauthenticatedInterceptor } from '../core/unauthenticated.interceptor';

/** Opens an address with the real routes, for whoever is given as logged in, against a fake server. */
export async function openPage(url: string, user: Account | null = null) {
  TestBed.configureTestingModule({
    providers: [
      provideRouter(routes, withComponentInputBinding()),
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

  const type = (values: Record<string, string>) => {
    for (const [field, value] of Object.entries(values)) {
      const input = page().querySelector<HTMLInputElement>(`#${field}`)!;
      input.value = value;
      input.dispatchEvent(new Event('input'));
    }
  };
  const texts = (selector: string, root: Element = page()) =>
    [...root.querySelectorAll(selector)].map((element) => element.textContent!.trim());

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
    valueOf: (field: string) => page().querySelector<HTMLInputElement>(`#${field}`)?.value,
    inputs: () => page().querySelectorAll('input').length,
    headings: () => texts('h1, h2'),
    buttons: () => texts('button'),
    disabledButtons: () => texts('button:disabled'),
    data: () => texts('dd'),
    /** What is announced as a status; an empty region says nothing. */
    statuses: () => texts('[role="status"]').filter((text) => text !== ''),
    rows: () => [...page().querySelectorAll('tr')].map((row) => texts('th, td', row)),
    /** How many columns each body row takes up. */
    rowSpans: () =>
      [...page().querySelectorAll<HTMLTableRowElement>('tbody tr')].map((row) =>
        [...row.cells].reduce((columns, cell) => columns + cell.colSpan, 0),
      ),
    linksTo: (text: string) =>
      [...page().querySelectorAll('a')]
        .filter((link) => link.textContent!.trim() === text)
        .map((link) => link.getAttribute('href')),
    click: (text: string) =>
      [...page().querySelectorAll('button')]
        .find((button) => button.textContent!.trim() === text)!
        .click(),
    type,
    submit: (values: Record<string, string>) => {
      type(values);
      page().querySelector('form')!.dispatchEvent(new Event('submit'));
    },
  };
}

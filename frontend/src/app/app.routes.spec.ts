import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { routes } from './app.routes';

describe('rotas', () => {
  beforeEach(() => TestBed.configureTestingModule({ providers: [provideRouter(routes)] }));

  const textAt = async (url: string) => {
    const harness = await RouterTestingHarness.create(url);
    return harness.routeNativeElement?.textContent ?? '';
  };

  it('abre a página inicial em /', async () => {
    expect(await textAt('/')).toContain('Ingressos para eventos pequenos');
  });

  it('mostra o aviso em endereço inexistente', async () => {
    expect(await textAt('/nao-existe')).toContain('Página não encontrada');
  });
});

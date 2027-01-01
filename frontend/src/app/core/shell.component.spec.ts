import { TestBed } from '@angular/core/testing';
import { organizer, participant } from '../testing/accounts';
import { openPage } from '../testing/page';
import { Account } from './session.service';
import { ShellComponent } from './shell.component';

describe('moldura', () => {
  const openShell = async (user: Account | null) => {
    const page = await openPage('/', user);
    const fixture = TestBed.createComponent(ShellComponent);
    await fixture.whenStable();
    const topbar = (fixture.nativeElement as HTMLElement).querySelector('header')!;
    return { page, fixture, topbar };
  };

  it('oferece entrar e criar conta ao visitante', async () => {
    const { topbar } = await openShell(null);

    expect(topbar.textContent).toContain('Entrar');
    expect(topbar.textContent).toContain('Criar conta');
    expect(topbar.textContent).not.toContain('Sair');
    expect(topbar.textContent).not.toContain('Meus ingressos');
  });

  it('mostra ao participante o nome, a saída e os próprios ingressos', async () => {
    const { topbar } = await openShell(participant);

    expect(topbar.textContent).toContain('participante1');
    expect(topbar.textContent).toContain('Sair');
    expect(topbar.textContent).not.toContain('Entrar');
    expect(topbar.textContent).not.toContain('Meus eventos');
    const tickets = [...topbar.querySelectorAll('a')].find(
      (link) => link.textContent === 'Meus ingressos',
    );
    expect(tickets?.getAttribute('href')).toBe('/tickets');
  });

  it('sai, esquece a pessoa e volta à página inicial', async () => {
    const { page, fixture, topbar } = await openShell(organizer);
    expect(topbar.textContent).toContain('Meus eventos');
    expect(topbar.textContent).not.toContain('Meus ingressos');

    topbar.querySelector('button')!.click();
    page.server
      .expectOne({ method: 'DELETE', url: '/api/internal/session' })
      .flush(null, { status: 204, statusText: 'No Content' });
    await page.settle();
    await fixture.whenStable();

    expect(page.path()).toBe('/');
    expect(topbar.textContent).not.toContain('organizador1');
    expect(topbar.textContent).toContain('Entrar');
  });

  it('continua na sessão e avisa quando a saída falha', async () => {
    const { page, fixture, topbar } = await openShell(participant);

    topbar.querySelector('button')!.click();
    page.server
      .expectOne({ method: 'DELETE', url: '/api/internal/session' })
      .flush({ error: 'internal_error' }, { status: 500, statusText: 'Erro' });
    await page.settle();
    await fixture.whenStable();

    expect(topbar.textContent).toContain('participante1');
    expect(fixture.nativeElement.textContent).toContain('Algo deu errado. Tente de novo.');
  });
});

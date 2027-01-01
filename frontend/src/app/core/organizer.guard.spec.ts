import { openPage } from '../testing/page';
import { organizer, participant } from '../testing/accounts';

describe('área de organizador', () => {
  it('leva o visitante ao login, guardando o endereço pedido', async () => {
    const page = await openPage('/organizer?x=1');

    expect(page.path()).toBe('/login?returnUrl=%2Forganizer%3Fx%3D1');
    page.server.verify();
  });

  it('mostra só o aviso ao participante, sem pedir dados da área', async () => {
    const page = await openPage('/organizer', participant);

    expect(page.path()).toBe('/organizer');
    expect(page.text().trim()).toBe('Acesso restrito a organizadores.');
    page.server.verify();
  });

  it('abre a área para o organizador, com o nome vindo da API', async () => {
    const page = await openPage('/organizer', organizer);

    page.server
      .expectOne('/api/internal/organizer/profile')
      .flush({ id: organizer.id, name: 'Nome da API', email: organizer.email });
    await page.settle();

    expect(page.text()).toContain('Área de organizador');
    expect(page.text()).toContain('Nome da API');
  });

  it('mostra o aviso se o servidor recusar o papel', async () => {
    const page = await openPage('/organizer', organizer);

    page.server
      .expectOne('/api/internal/organizer/profile')
      .flush({ error: 'forbidden' }, { status: 403, statusText: 'Forbidden' });
    await page.settle();

    expect(page.text().trim()).toBe('Acesso restrito a organizadores.');
  });

  it('leva ao login quando a sessão foi encerrada no servidor', async () => {
    const page = await openPage('/organizer', organizer);

    page.server
      .expectOne('/api/internal/organizer/profile')
      .flush({ error: 'unauthenticated' }, { status: 401, statusText: 'Unauthorized' });
    await page.settle();

    expect(page.session.user()).toBeNull();
    expect(page.path()).toBe('/login?returnUrl=%2Forganizer');
  });
});

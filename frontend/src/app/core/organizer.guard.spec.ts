import { openPage } from '../testing/page';
import { organizer, participant } from '../testing/accounts';

const EVENTS = '/api/internal/organizer/events';
const ADDRESSES = ['/organizer', '/organizer/events/new', '/organizer/events/algum-id'];

describe('área de organizador', () => {
  it('leva o visitante ao login, guardando o endereço pedido', async () => {
    const page = await openPage('/organizer?x=1');

    expect(page.path()).toBe('/login?returnUrl=%2Forganizer%3Fx%3D1');
    page.server.verify();
  });

  it.each(ADDRESSES)('leva o visitante de %s ao login, sem pedir dados', async (url) => {
    const page = await openPage(url);

    expect(page.path()).toBe(`/login?returnUrl=${encodeURIComponent(url)}`);
    page.server.verify();
  });

  it.each(ADDRESSES)('mostra só o aviso ao participante em %s, sem pedir dados', async (url) => {
    const page = await openPage(url, participant);

    expect(page.path()).toBe(url);
    expect(page.text().trim()).toBe('Acesso restrito a organizadores.');
    page.server.verify();
  });

  it('abre a área para o organizador, com os eventos vindos da API', async () => {
    const page = await openPage('/organizer', organizer);

    page.server
      .expectOne(EVENTS)
      .flush([{ id: 'x', name: 'Nome da API', startsAt: '2027-02-06T14:00:00-03:00', status: 'DRAFT' }]);
    await page.settle();

    expect(page.text()).toContain('Área de organizador');
    expect(page.text()).toContain('Nome da API');
  });

  it('mostra o aviso se o servidor recusar o papel', async () => {
    const page = await openPage('/organizer', organizer);

    page.server
      .expectOne(EVENTS)
      .flush({ error: 'forbidden' }, { status: 403, statusText: 'Forbidden' });
    await page.settle();

    expect(page.text().trim()).toBe('Acesso restrito a organizadores.');
  });

  it('leva ao login quando a sessão foi encerrada no servidor', async () => {
    const page = await openPage('/organizer', organizer);

    page.server
      .expectOne(EVENTS)
      .flush({ error: 'unauthenticated' }, { status: 401, statusText: 'Unauthorized' });
    await page.settle();

    expect(page.session.user()).toBeNull();
    expect(page.path()).toBe('/login?returnUrl=%2Forganizer');
  });
});

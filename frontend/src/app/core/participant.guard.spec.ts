import { organizer, participant } from '../testing/accounts';
import { draft } from '../testing/events';
import { openPage } from '../testing/page';

const ADDRESSES = [`/events/${draft.id}/purchase`, '/tickets'];

describe('páginas de participante', () => {
  it.each(ADDRESSES)('leva o visitante de %s ao login, sem pedir dados', async (url) => {
    const page = await openPage(url);

    expect(page.path()).toBe(`/login?returnUrl=${encodeURIComponent(url)}`);
    page.server.verify();
  });

  it('volta à página de compra depois do login', async () => {
    const page = await openPage(ADDRESSES[0]);

    page.submit({ email: participant.email, password: 'participante1' });
    page.server
      .expectOne({ method: 'POST', url: '/api/internal/session' })
      .flush({ authenticated: true, user: participant });
    await page.settle();

    expect(page.path()).toBe(ADDRESSES[0]);
  });

  it.each(ADDRESSES)('mostra só o aviso ao organizador em %s, sem pedir dados', async (url) => {
    const page = await openPage(url, organizer);

    expect(page.path()).toBe(url);
    expect(page.text().trim()).toBe('Acesso restrito a participantes.');
    page.server.verify();
  });

  it.each(ADDRESSES)('abre %s para o participante', async (url) => {
    const page = await openPage(url, participant);

    expect(page.path()).toBe(url);
    expect(page.text()).not.toContain('Acesso restrito');
  });
});

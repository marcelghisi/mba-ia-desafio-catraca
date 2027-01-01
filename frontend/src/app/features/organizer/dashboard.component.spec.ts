import { organizer } from '../../testing/accounts';
import { numbers } from '../../testing/dashboard';
import { draft } from '../../testing/events';
import { openPage } from '../../testing/page';

/** Exercised inside the management page, which is where it lives and what its refusals replace. */
describe('painel', () => {
  const ADDRESS = `/organizer/events/${draft.id}`;
  const EVENT = `/api/internal${ADDRESS}`;
  const DASHBOARD = { method: 'GET', url: `${EVENT}/dashboard` };
  const FAILED = 'Algo deu errado. Tente de novo.';
  const SHOWN = [
    ['Confirmados', '3'],
    ['Pendentes', '1'],
    ['Check-ins', '2'],
    ['Vagas disponíveis', '6'],
    ['Receita', 'R$\u00a0330,00'],
    ['Estornados', '4'],
  ];

  const open = async (status = 'PUBLISHED') => {
    const page = await openPage(ADDRESS, organizer);
    page.server.expectOne({ method: 'GET', url: EVENT }).flush({ ...draft, status });
    await page.settle();
    return page;
  };
  type Page = Awaited<ReturnType<typeof open>>;

  const shown = (page: Page) =>
    [...page.harness.routeNativeElement!.querySelectorAll('app-dashboard dl > div')].map((number) =>
      [...number.querySelectorAll('dt, dd')].map((element) => element.textContent!.trim()),
    );
  const answer = async (page: Page, body: object, status = 200) => {
    page.server.expectOne(DASHBOARD).flush(body, { status, statusText: 'Resposta' });
    await page.settle();
  };
  const checkIn = async (page: Page) => {
    page.click('Fazer check-in');
    page.server
      .expectOne({ method: 'POST', url: `${EVENT}/check-ins` })
      .flush({ result: 'ADMITTED' });
    await page.settle();
  };
  const cancel = async (page: Page) => {
    page.click('Cancelar evento');
    page.server
      .expectOne({ method: 'POST', url: `${EVENT}/cancellation` })
      .flush({ ...draft, status: 'CANCELLED' });
    await page.settle();
  };

  it.each(['DRAFT', 'PUBLISHED', 'CANCELLED'])('mostra os seis números em %s', async (status) => {
    const page = await open(status);

    await answer(page, numbers);

    expect(shown(page)).toEqual(SHOWN);
    page.server.verify();
  });

  it('mostra os zeros de um evento sem ingressos', async () => {
    const page = await open();

    await answer(page, {
      confirmed: 0,
      pending: 0,
      checkIns: 0,
      availableSeats: 10,
      revenueCents: 0,
      refunded: 0,
    });

    expect(shown(page).map(([, value]) => value)).toEqual(['0', '0', '0', '10', 'R$\u00a00,00', '0']);
  });

  it('não mostra número nenhum antes da resposta', async () => {
    const page = await open();

    expect(shown(page)).toEqual([]);
    expect(page.text()).not.toContain(FAILED);
  });

  it('avisa da falha no lugar dos números, e o resto da página funciona', async () => {
    const page = await open();

    await answer(page, { error: 'internal_error' }, 500);

    expect(shown(page)).toEqual([]);
    expect(page.text()).toContain(FAILED);
    expect(page.valueOf('name')).toBe(draft.name);

    await checkIn(page);
    await answer(page, numbers);
    expect(page.statuses()).toEqual(['Entrada liberada']);
    expect(shown(page)).toEqual(SHOWN);
    expect(page.text()).not.toContain(FAILED);
  });

  it('mantém os números até a nova resposta, e os tira se ela falhar', async () => {
    const page = await open();
    await answer(page, numbers);

    await checkIn(page);
    expect(shown(page)).toEqual(SHOWN);

    page.server.expectOne(DASHBOARD).error(new ProgressEvent('error'));
    await page.settle();
    expect(shown(page)).toEqual([]);
    expect(page.text()).toContain(FAILED);
    expect(page.statuses()).toEqual(['Entrada liberada']);
  });

  it('descarta a resposta atrasada, de antes do cancelamento', async () => {
    const page = await open();
    await answer(page, numbers);
    await checkIn(page);
    const late = page.server.expectOne(DASHBOARD);
    await cancel(page);

    const [latest] = page.server.match(DASHBOARD).filter((request) => request !== late);
    latest.flush({ ...numbers, revenueCents: 0 });
    await page.settle();
    if (!late.cancelled) late.flush(numbers);
    await page.settle();

    expect(shown(page)).toContainEqual(['Receita', 'R$\u00a00,00']);
  });

  it.each([
    [403, 'forbidden', 'Acesso restrito a organizadores.'],
    [404, 'event_not_found', 'Evento não encontrado.'],
  ])('troca a página inteira em %i', async (status, error, message) => {
    const page = await open();

    await answer(page, { error }, status);

    expect(page.text().trim()).toBe(message);
  });

  it('vai para o login, com volta à gestão, quando a sessão acabou', async () => {
    const page = await open();

    await answer(page, { error: 'unauthenticated' }, 401);

    expect(page.path()).toBe(`/login?returnUrl=${encodeURIComponent(ADDRESS)}`);
  });

  it.each([
    [403, 'forbidden'],
    [404, 'event_not_found'],
  ])('não é pedido quando o evento responde %i', async (status, error) => {
    const page = await openPage(ADDRESS, organizer);
    page.server
      .expectOne({ method: 'GET', url: EVENT })
      .flush({ error }, { status, statusText: 'Resposta' });
    await page.settle();

    page.server.expectNone(DASHBOARD);
  });
});

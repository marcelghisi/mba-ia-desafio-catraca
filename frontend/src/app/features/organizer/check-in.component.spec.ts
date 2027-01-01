import { organizer } from '../../testing/accounts';
import { numbers } from '../../testing/dashboard';
import { draft } from '../../testing/events';
import { openPage } from '../../testing/page';

/** Exercised inside the management page, which is where it lives and what its refusals replace. */
describe('check-in', () => {
  const ADDRESS = `/organizer/events/${draft.id}`;
  const EVENT = `/api/internal${ADDRESS}`;
  const CHECK_IN = { method: 'POST', url: `${EVENT}/check-ins` };
  const DASHBOARD = { method: 'GET', url: `${EVENT}/dashboard` };
  const ACTION = 'Fazer check-in';

  const open = async (status = 'PUBLISHED') => {
    const page = await openPage(ADDRESS, organizer);
    page.server.expectOne({ method: 'GET', url: EVENT }).flush({ ...draft, status });
    await page.settle();
    page.server.expectOne(DASHBOARD).flush(numbers);
    await page.settle();
    return page;
  };
  type Page = Awaited<ReturnType<typeof open>>;

  const send = (page: Page, code: string) => {
    page.type({ code });
    page.click(ACTION);
    return page.server.expectOne(CHECK_IN);
  };
  const answer = async (page: Page, code: string, body: object, status = 200) => {
    send(page, code).flush(body, { status, statusText: 'Resposta' });
    await page.settle();
  };

  it.each([
    ['INVALID_TICKET', 'Ingresso inválido para este evento', 'notice-danger'],
    ['EVENT_CANCELLED', 'Evento cancelado', 'notice-danger'],
    ['NOT_CONFIRMED', 'Ingresso não confirmado', 'notice-danger'],
    ['ALREADY_USED', 'Ingresso já utilizado', 'notice-danger'],
    ['ADMITTED', 'Entrada liberada', 'notice-success'],
  ])('mostra a mensagem de %s', async (result, message, notice) => {
    const page = await open();

    const request = send(page, 'K7M2Q9XA');
    expect(request.request.body).toEqual({ code: 'K7M2Q9XA' });
    request.flush({ result });
    await page.settle();

    expect(page.statuses()).toEqual([message]);
    expect(page.harness.routeNativeElement!.querySelector(`.${notice}`)?.textContent?.trim()).toBe(
      message,
    );
    expect(page.valueOf('code')).toBe('K7M2Q9XA');
    expect(page.path()).toBe(ADDRESS);
    page.server.expectOne(DASHBOARD).flush({ ...numbers, checkIns: 77 });
    await page.settle();
    expect(page.data()).toContain('77');
    expect(page.statuses()).toEqual([message]);
  });

  it('mostra o erro do campo vazio, e nenhuma mensagem de check-in', async () => {
    const page = await open();

    await answer(
      page,
      '',
      { error: 'invalid_request', fields: [{ field: 'code', code: 'required' }] },
      422,
    );

    expect(page.errorOf('code')).toBe('Informe o código do ingresso.');
    expect(page.statuses()).toEqual([]);
    page.server.expectNone(DASHBOARD);

    await answer(page, 'K7M2Q9XA', { result: 'ADMITTED' });
    expect(page.errorOf('code')).toBeUndefined();
  });

  it('mostra o erro geral quando a resposta não chega, e deixa tentar de novo', async () => {
    const page = await open();

    send(page, 'K7M2Q9XA').error(new ProgressEvent('error'));
    await page.settle();
    expect(page.text()).toContain('Algo deu errado. Tente de novo.');
    expect(page.text()).not.toContain('Entrada liberada');
    page.server.expectNone(DASHBOARD);

    await answer(page, 'K7M2Q9XA', { result: 'ADMITTED' });
    expect(page.text()).not.toContain('Algo deu errado. Tente de novo.');
    expect(page.statuses()).toEqual(['Entrada liberada']);
  });

  it('envia uma vez só até a resposta, sem o resultado anterior', async () => {
    const page = await open();
    await answer(page, 'K7M2Q9XA', { result: 'ADMITTED' });

    const pending = send(page, 'K7M2Q9XB');
    await page.settle();
    expect(page.statuses()).toEqual([]);
    page.click(ACTION);
    page.server.expectNone(CHECK_IN);

    pending.flush({ result: 'ALREADY_USED' });
    await page.settle();
    expect(page.statuses()).toEqual(['Ingresso já utilizado']);
  });

  it.each([
    [403, 'forbidden', 'Acesso restrito a organizadores.'],
    [404, 'event_not_found', 'Evento não encontrado.'],
  ])('troca a página inteira em %i', async (status, error, message) => {
    const page = await open();

    await answer(page, 'K7M2Q9XA', { error }, status);

    expect(page.text().trim()).toBe(message);
  });

  it('vai para o login, com volta à gestão, quando a sessão acabou', async () => {
    const page = await open();

    await answer(page, 'K7M2Q9XA', { error: 'unauthenticated' }, 401);

    expect(page.path()).toBe(`/login?returnUrl=${encodeURIComponent(ADDRESS)}`);
  });

  it('não aparece no rascunho', async () => {
    const page = await open('DRAFT');

    expect(page.headings()).not.toContain('Check-in');
    expect(page.buttons()).not.toContain(ACTION);
    expect(page.valueOf('code')).toBeUndefined();
  });

  it('dá lugar ao aviso em evento cancelado', async () => {
    const page = await open('CANCELLED');

    expect(page.headings()).toEqual([draft.name, 'Dados do evento', 'Check-in']);
    expect(page.text()).toContain('Evento cancelado');
    expect(page.inputs()).toBe(0);
    expect(page.buttons()).toEqual([]);
  });
});

import { organizer } from '../../testing/accounts';
import { numbers } from '../../testing/dashboard';
import { draft } from '../../testing/events';
import { openPage } from '../../testing/page';

describe('gestão do evento', () => {
  const ADDRESS = `/organizer/events/${draft.id}`;
  const EVENT = `/api/internal${ADDRESS}`;
  const PUBLICATION = { method: 'POST', url: `${EVENT}/publication` };
  const CANCELLATION = { method: 'POST', url: `${EVENT}/cancellation` };
  const EDITION = { method: 'PUT', url: EVENT };
  const DASHBOARD = { method: 'GET', url: `${EVENT}/dashboard` };

  const manage = async (event: object, status = 200) => {
    const page = await openPage(ADDRESS, organizer);
    page.server
      .expectOne({ method: 'GET', url: EVENT })
      .flush(event, { status, statusText: 'Resposta' });
    await page.settle();
    if (status === 200) await answerDashboard(page);
    return page;
  };
  type Page = Awaited<ReturnType<typeof openPage>>;

  const answerDashboard = async (page: Page, confirmed = numbers.confirmed) => {
    page.server.expectOne(DASHBOARD).flush({ ...numbers, confirmed });
    await page.settle();
  };

  it('mostra o rascunho com os campos preenchidos e a publicação', async () => {
    const page = await manage(draft);

    expect(page.headings()).toEqual([draft.name, 'Editar evento']);
    expect(page.text()).toContain('rascunho');
    expect(page.valueOf('name')).toBe(draft.name);
    expect(page.valueOf('startsAt')).toBe('2027-02-06T14:00');
    expect(page.valueOf('venue')).toBe('Ateliê Central');
    expect(page.valueOf('capacity')).toBe('4');
    expect(page.valueOf('priceCents')).toBe('80,00');
    expect(page.buttons()).toEqual(['Publicar', 'Salvar']);
  });

  it('publica sem salvar nem apagar o que foi digitado', async () => {
    const page = await manage(draft);
    page.type({ name: 'Ainda não salvo' });

    page.click('Publicar');
    page.server.expectOne(PUBLICATION).flush({ ...draft, status: 'PUBLISHED' });
    await page.settle();

    expect(page.text()).toContain('publicado');
    expect(page.headings()[0]).toBe(draft.name);
    expect(page.valueOf('name')).toBe('Ainda não salvo');
    expect(page.headings()).toEqual([draft.name, 'Editar evento', 'Check-in', 'Cancelar evento']);
    expect(page.buttons()).toEqual(['Salvar', 'Fazer check-in', 'Cancelar evento']);
    await answerDashboard(page);
    page.server.verify();
  });

  it('salva a edição e mostra o que ficou gravado', async () => {
    const page = await manage({ ...draft, status: 'PUBLISHED' });

    page.submit({ name: ' Oficina ', priceCents: '150', capacity: '12' });
    const request = page.server.expectOne(EDITION);
    expect(request.request.body).toEqual({
      name: ' Oficina ',
      startsAt: '2027-02-06T14:00',
      venue: 'Ateliê Central',
      capacity: 12,
      priceCents: 15000,
    });
    request.flush({
      ...draft,
      name: 'Oficina',
      capacity: 12,
      priceCents: 15000,
      status: 'PUBLISHED',
    });
    await page.settle();

    expect(page.path()).toBe(ADDRESS);
    expect(page.headings()[0]).toBe('Oficina');
    expect(page.valueOf('name')).toBe('Oficina');
    expect(page.valueOf('priceCents')).toBe('150,00');
  });

  it('avisa que salvou, e o aviso some na tentativa seguinte', async () => {
    const page = await manage(draft);
    expect(page.statuses()).toEqual([]);

    page.submit({ name: 'Oficina' });
    page.server.expectOne(EDITION).flush({ ...draft, name: 'Oficina' });
    await page.settle();
    expect(page.statuses()).toEqual(['Alterações salvas.']);

    page.submit({ capacity: '0' });
    const refused = page.server.expectOne(EDITION);
    await page.settle();
    expect(page.statuses()).toEqual([]);

    refused.flush(
      { error: 'invalid_request', fields: [{ field: 'capacity', code: 'too_small' }] },
      { status: 422, statusText: 'Erro' },
    );
    await page.settle();
    expect(page.errorOf('capacity')).toBe('Informe um número inteiro a partir de 1.');
    expect(page.statuses()).toEqual([]);
  });

  it('não deixa o aviso de edição salva junto do erro ao publicar', async () => {
    const page = await manage(draft);
    const failPublication = async () => {
      page.click('Publicar');
      page.server
        .expectOne(PUBLICATION)
        .flush({ error: 'internal_error' }, { status: 500, statusText: 'Erro' });
      await page.settle();
    };
    const saveEdition = async () => {
      page.submit({});
      page.server.expectOne(EDITION).flush(draft);
      await page.settle();
    };

    await saveEdition();
    expect(page.statuses()).toEqual(['Alterações salvas.']);

    await failPublication();
    expect(page.text()).toContain('Algo deu errado. Tente de novo.');
    expect(page.statuses()).toEqual([]);

    await saveEdition();
    expect(page.text()).not.toContain('Algo deu errado. Tente de novo.');
    expect(page.statuses()).toEqual(['Alterações salvas.']);
  });

  it('não avisa ao publicar', async () => {
    const page = await manage(draft);

    page.click('Publicar');
    page.server.expectOne(PUBLICATION).flush({ ...draft, status: 'PUBLISHED' });
    await page.settle();

    expect(page.statuses()).toEqual([]);
  });

  it('mostra o erro do campo e mantém o que foi digitado', async () => {
    const page = await manage(draft);

    page.submit({ capacity: '1' });
    page.server.expectOne(EDITION).flush(
      { error: 'invalid_request', fields: [{ field: 'capacity', code: 'below_occupied' }] },
      { status: 422, statusText: 'Erro' },
    );
    await page.settle();

    expect(page.errorOf('capacity')).toBe('A lotação não pode ser menor que as vagas ocupadas.');
    expect(page.valueOf('capacity')).toBe('1');
  });

  it('mostra o evento cancelado só para leitura', async () => {
    const page = await manage({ ...draft, status: 'CANCELLED' });

    expect(page.headings()).toEqual([draft.name, 'Dados do evento', 'Check-in']);
    expect(page.text()).toContain('cancelado');
    for (const data of [draft.name, '06/02/2027, 14:00', 'Ateliê Central', '4', '80,00']) {
      expect(page.data()).toContain(data);
    }
    expect(page.buttons()).toEqual([]);
    expect(page.inputs()).toBe(0);
  });

  it.each(['Publicar', 'Salvar'])('recarrega o evento cancelado no meio de %s', async (action) => {
    const page = await manage(draft);

    if (action === 'Publicar') page.click(action);
    else page.submit({});
    page.server
      .expectOne(action === 'Publicar' ? PUBLICATION : EDITION)
      .flush({ error: 'event_cancelled' }, { status: 409, statusText: 'Conflict' });
    await page.settle();
    page.server
      .expectOne({ method: 'GET', url: EVENT })
      .flush({ ...draft, status: 'CANCELLED' });
    await page.settle();

    expect(page.headings()).toEqual([draft.name, 'Dados do evento', 'Check-in']);
    expect(page.buttons()).toEqual([]);
  });

  const published = { ...draft, status: 'PUBLISHED' };
  const CANCEL_FAILED = 'Não foi possível cancelar o evento. Tente de novo.';

  it('só oferece o cancelamento em evento publicado', async () => {
    const page = await manage(published);

    expect(page.headings()).toEqual([draft.name, 'Editar evento', 'Check-in', 'Cancelar evento']);
    expect(page.text()).toContain('O cancelamento é irreversível.');
    expect(page.buttons()).toEqual(['Salvar', 'Fazer check-in', 'Cancelar evento']);
  });

  it('cancela com um pedido só e mostra o evento só para leitura', async () => {
    const page = await manage(published);

    page.click('Cancelar evento');
    page.click('Cancelar evento');
    const request = page.server.expectOne(CANCELLATION);
    await page.settle();
    expect(page.disabledButtons()).toEqual(['Cancelar evento']);

    request.flush({ ...draft, status: 'CANCELLED' });
    await page.settle();

    expect(page.headings()).toEqual([draft.name, 'Dados do evento', 'Check-in']);
    expect(page.text()).toContain('cancelado');
    expect(page.buttons()).toEqual([]);
    expect(page.inputs()).toBe(0);
    expect(page.statuses()).toEqual([]);
    await answerDashboard(page);
    page.server.verify();
  });

  it('avisa da falha ao cancelar, mantém o que foi digitado e deixa tentar de novo', async () => {
    const page = await manage(published);
    page.type({ name: 'Ainda não salvo' });

    page.click('Cancelar evento');
    page.server
      .expectOne(CANCELLATION)
      .flush({ error: 'internal_error' }, { status: 500, statusText: 'Erro' });
    await page.settle();

    expect(page.text()).toContain(CANCEL_FAILED);
    expect(page.text()).toContain('publicado');
    expect(page.valueOf('name')).toBe('Ainda não salvo');
    expect(page.buttons()).toEqual(['Salvar', 'Fazer check-in', 'Cancelar evento']);
    expect(page.disabledButtons()).toEqual([]);

    page.click('Cancelar evento');
    const retry = page.server.expectOne(CANCELLATION);
    await page.settle();
    expect(page.text()).not.toContain(CANCEL_FAILED);

    retry.flush({ ...draft, status: 'CANCELLED' });
    await page.settle();
    expect(page.text()).toContain('cancelado');
  });

  it('tira o aviso de edição salva ao cancelar', async () => {
    const page = await manage(published);
    page.submit({});
    page.server.expectOne(EDITION).flush(published);
    await page.settle();
    expect(page.statuses()).toEqual(['Alterações salvas.']);

    page.click('Cancelar evento');
    const request = page.server.expectOne(CANCELLATION);
    await page.settle();
    expect(page.statuses()).toEqual([]);

    request.flush({ error: 'internal_error' }, { status: 500, statusText: 'Erro' });
    await page.settle();
    expect(page.statuses()).toEqual([]);
  });

  it('recarrega, sem mensagem de erro, o evento já cancelado em outra aba', async () => {
    const page = await manage(published);

    page.click('Cancelar evento');
    page.server
      .expectOne(CANCELLATION)
      .flush({ error: 'event_cancelled' }, { status: 409, statusText: 'Conflict' });
    await page.settle();
    page.server.expectOne({ method: 'GET', url: EVENT }).flush({ ...draft, status: 'CANCELLED' });
    await page.settle();

    expect(page.headings()).toEqual([draft.name, 'Dados do evento', 'Check-in']);
    expect(page.text()).not.toContain(CANCEL_FAILED);
    expect(page.buttons()).toEqual([]);
  });

  it('mostra só o aviso em evento inexistente ou alheio', async () => {
    const page = await manage({ error: 'event_not_found' }, 404);

    expect(page.text().trim()).toBe('Evento não encontrado.');
  });

  it('mostra o aviso geral em falha ao publicar e continua na página', async () => {
    const page = await manage(draft);

    page.click('Publicar');
    page.server
      .expectOne(PUBLICATION)
      .flush({ error: 'internal_error' }, { status: 500, statusText: 'Erro' });
    await page.settle();

    expect(page.text()).toContain('Algo deu errado. Tente de novo.');
    expect(page.buttons()).toEqual(['Publicar', 'Salvar']);
  });

  const failed = { status: 500, statusText: 'Erro' };
  const invalid = { status: 422, statusText: 'Erro' };
  const save = (page: Page) => page.submit({ name: 'Oficina' });
  const publish = (page: Page) => page.click('Publicar');
  const cancel = (page: Page) => page.click('Cancelar evento');

  it.each([
    ['salvar', draft, save, EDITION, draft],
    ['publicar', draft, publish, PUBLICATION, published],
    ['cancelar', published, cancel, CANCELLATION, { ...draft, status: 'CANCELLED' }],
  ])('busca os números uma vez depois de %s', async (_, event, act, request, answer) => {
    const page = await manage(event);

    act(page);
    const sent = page.server.expectOne(request);
    await page.settle();
    page.server.expectNone(DASHBOARD);
    sent.flush(answer);
    await page.settle();
    await answerDashboard(page, 77);

    expect(page.data()).toContain('77');
    page.server.verify();
  });

  it.each([
    ['dado inválido', draft, save, EDITION, invalid],
    ['falha ao salvar', draft, save, EDITION, failed],
    ['falha ao publicar', draft, publish, PUBLICATION, failed],
    ['falha ao cancelar', published, cancel, CANCELLATION, failed],
  ])('não busca os números depois de %s', async (_, event, act, request, refusal) => {
    const page = await manage(event);

    act(page);
    page.server.expectOne(request).flush({ error: 'recusado' }, refusal);
    await page.settle();

    page.server.verify();
  });

  it('busca os números do evento já cancelado em outra aba', async () => {
    const page = await manage(published);

    cancel(page);
    page.server
      .expectOne(CANCELLATION)
      .flush({ error: 'event_cancelled' }, { status: 409, statusText: 'Conflict' });
    await page.settle();
    page.server.expectOne({ method: 'GET', url: EVENT }).flush({ ...draft, status: 'CANCELLED' });
    await page.settle();
    await answerDashboard(page, 77);

    expect(page.data()).toContain('77');
    page.server.verify();
  });

  it('não perde o que foi digitado quando os números mudam', async () => {
    const page = await manage(published);
    page.type({ name: 'Ainda não salvo' });

    page.click('Fazer check-in');
    page.server
      .expectOne({ method: 'POST', url: `${EVENT}/check-ins` })
      .flush({ result: 'ADMITTED' });
    await page.settle();
    await answerDashboard(page, 77);

    expect(page.data()).toContain('77');
    expect(page.valueOf('name')).toBe('Ainda não salvo');
  });
});

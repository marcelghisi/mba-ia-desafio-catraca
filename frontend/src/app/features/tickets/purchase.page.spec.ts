import { participant } from '../../testing/accounts';
import { draft } from '../../testing/events';
import { openPage } from '../../testing/page';
import { pendingTicket } from '../../testing/tickets';

describe('compra', () => {
  const { id, name, startsAt, venue, priceCents } = draft;
  const ADDRESS = `/events/${id}/purchase`;
  const PURCHASE = { method: 'POST', url: `/api/internal/events/${id}/purchases` };
  const onSale = { id, name, startsAt, venue, priceCents, availableSeats: 4 };
  const SHOWCASE = '/api/internal/events';

  const open = async (events: object, status = 200) => {
    const page = await openPage(ADDRESS, participant);
    page.server.expectOne(SHOWCASE).flush(events, { status, statusText: 'Resposta' });
    await page.settle();
    return page;
  };

  const buy = async (cardNumber: string, status: number, body: object) => {
    const page = await open([{ ...onSale, id: 'outro', name: 'Outro' }, onSale]);
    page.submit({ cardNumber });
    const request = page.server.expectOne(PURCHASE);
    await page.settle();
    const disabledWhileSending = page.harness.routeNativeElement!.querySelector('button')!.disabled;
    request.flush(body, { status, statusText: 'Resposta' });
    await page.settle();
    return { page, sent: request.request.body, disabledWhileSending };
  };

  it('mostra os dados do evento e o campo do cartão', async () => {
    const page = await open([onSale]);

    expect(page.headings()).toEqual(['Comprar ingresso']);
    for (const data of [name, '06/02/2027, 14:00', venue, 'R$\u00a080,00']) {
      expect(page.text()).toContain(data);
    }
    expect(page.inputs()).toBe(1);
    expect(page.buttons()).toEqual(['Comprar']);
  });

  it('envia o cartão como foi digitado, uma vez só, e vai para os ingressos', async () => {
    const { page, sent, disabledWhileSending } = await buy('4000000000000001', 201, pendingTicket);

    expect(sent).toEqual({ cardNumber: '4000000000000001' });
    expect(disabledWhileSending).toBe(true);
    expect(page.path()).toBe('/tickets');
  });

  it.each(['required', 'malformed'])('mostra o erro %s junto do campo', async (code) => {
    const { page, sent } = await buy('4000 00', 422, {
      error: 'invalid_request',
      fields: [{ field: 'cardNumber', code }],
    });

    expect(sent).toEqual({ cardNumber: '4000 00' });
    expect(page.errorOf('cardNumber')).toBe('Informe os 16 dígitos do cartão.');
    expect(page.valueOf('cardNumber')).toBe('4000 00');
    expect(page.path()).toBe(ADDRESS);
  });

  it('troca o campo e o botão pelo aviso quando a última vaga já foi', async () => {
    const { page } = await buy('4000000000000001', 409, { error: 'sold_out' });

    expect(page.text()).toContain('Ingressos esgotados');
    expect(page.text()).toContain(name);
    expect(page.inputs()).toBe(0);
    expect(page.buttons()).toEqual([]);
  });

  it('abre já com o aviso quando não há vaga', async () => {
    const page = await open([{ ...onSale, availableSeats: 0 }]);

    expect(page.text()).toContain('Ingressos esgotados');
    expect(page.inputs()).toBe(0);
    expect(page.buttons()).toEqual([]);
  });

  it('mostra só o aviso quando o evento não está na vitrine', async () => {
    const page = await open([{ ...onSale, id: 'outro' }]);

    expect(page.text().trim()).toBe('Evento não disponível para compra.');
  });

  it('mostra só o aviso quando o evento saiu da venda com a página aberta', async () => {
    const { page } = await buy('4000000000000001', 404, { error: 'event_not_available' });

    expect(page.text().trim()).toBe('Evento não disponível para compra.');
  });

  it('mostra só o aviso se o servidor recusar o papel', async () => {
    const { page } = await buy('4000000000000001', 403, { error: 'forbidden' });

    expect(page.text().trim()).toBe('Acesso restrito a participantes.');
  });

  it('leva ao login quando a sessão foi encerrada no servidor', async () => {
    const { page } = await buy('4000000000000001', 401, { error: 'unauthenticated' });

    expect(page.path()).toBe(`/login?returnUrl=${encodeURIComponent(ADDRESS)}`);
  });

  it('mostra o aviso geral em falha inesperada e deixa tentar de novo', async () => {
    const { page } = await buy('4000000000000001', 500, { error: 'internal_error' });

    expect(page.text()).toContain('Algo deu errado. Tente de novo.');
    expect(page.valueOf('cardNumber')).toBe('4000000000000001');
    expect(page.harness.routeNativeElement!.querySelector('button')!.disabled).toBe(false);
  });

  it('mostra o aviso geral quando o evento não pode ser carregado', async () => {
    const page = await open({ error: 'internal_error' }, 500);

    expect(page.text()).toContain('Algo deu errado. Tente de novo.');
    expect(page.text()).not.toContain('Evento não disponível');
  });
});

import { participant } from '../../testing/accounts';
import { openPage } from '../../testing/page';
import { pendingTicket } from '../../testing/tickets';

describe('meus ingressos', () => {
  const TICKETS = '/api/internal/tickets';

  const open = async (body: object, status = 200) => {
    const page = await openPage('/tickets', participant);
    expect(page.text()).not.toContain('Nenhum registro');
    page.server.expectOne(TICKETS).flush(body, { status, statusText: 'Resposta' });
    await page.settle();
    return page;
  };

  it('mostra evento, status com o rótulo do brief e código, na ordem do servidor', async () => {
    const statuses = ['PENDING', 'CONFIRMED', 'DECLINED', 'CANCELLED', 'REFUNDED'] as const;
    const page = await open(
      statuses.map((status) => ({ ...pendingTicket, id: status, status, code: `COD-${status}` })),
    );

    expect(page.headings()).toEqual(['Meus ingressos']);
    expect(page.rows()).toEqual([
      ['Evento', 'Status', 'Código'],
      [pendingTicket.eventName, 'pendente', 'COD-PENDING'],
      [pendingTicket.eventName, 'confirmado', 'COD-CONFIRMED'],
      [pendingTicket.eventName, 'recusado', 'COD-DECLINED'],
      [pendingTicket.eventName, 'cancelado', 'COD-CANCELLED'],
      [pendingTicket.eventName, 'estornado', 'COD-REFUNDED'],
    ]);
    const tags = [...page.harness.routeNativeElement!.querySelectorAll('.tag')];
    expect(tags.map((tag) => tag.className)).toEqual([
      'tag tag-pending',
      'tag tag-success',
      'tag tag-danger',
      'tag tag-neutral',
      'tag tag-info',
    ]);
  });

  it('mostra uma única linha quando não há ingressos', async () => {
    const page = await open([]);

    expect(page.rows()).toEqual([['Evento', 'Status', 'Código'], ['Nenhum registro']]);
    expect(page.rowSpans()).toEqual([3]);
  });

  it('avisa quando a lista não pode ser carregada', async () => {
    const page = await open({ error: 'internal_error' }, 500);

    expect(page.text()).toContain('Algo deu errado. Tente de novo.');
    expect(page.text()).not.toContain('Nenhum registro');
  });

  it('mostra só o aviso se o servidor recusar o papel', async () => {
    const page = await open({ error: 'forbidden' }, 403);

    expect(page.text().trim()).toBe('Acesso restrito a participantes.');
  });
});

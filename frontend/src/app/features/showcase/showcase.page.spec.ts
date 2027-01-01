import { draft } from '../../testing/events';
import { openPage } from '../../testing/page';

describe('vitrine', () => {
  const { id, name, startsAt, venue, priceCents } = draft;

  it('mostra os eventos à venda ao visitante, na ordem do servidor', async () => {
    const page = await openPage('/');

    page.server.expectOne('/api/internal/events').flush([
      { id, name, startsAt, venue, priceCents, availableSeats: 4 },
      { id: 'outro', name: 'Show', startsAt, venue, priceCents: 150000, availableSeats: 0 },
    ]);
    await page.settle();

    expect(page.path()).toBe('/');
    expect(page.headings()).toEqual(['Eventos']);
    expect(page.rows()).toEqual([
      ['Evento', 'Data e hora', 'Local', 'Preço', 'Vagas disponíveis'],
      ['Workshop de cerâmica', '06/02/2027, 14:00', 'Ateliê Central', 'R$\u00a080,00', '4'],
      ['Show', '06/02/2027, 14:00', 'Ateliê Central', 'R$\u00a01.500,00', '0'],
    ]);
  });

  it('mostra uma única linha quando não há eventos, só depois da resposta', async () => {
    const page = await openPage('/');
    expect(page.text()).not.toContain('Nenhum registro');

    page.server.expectOne('/api/internal/events').flush([]);
    await page.settle();

    expect(page.rows()).toEqual([
      ['Evento', 'Data e hora', 'Local', 'Preço', 'Vagas disponíveis'],
      ['Nenhum registro'],
    ]);
    expect(page.rowSpans()).toEqual([5]);
  });

  it('avisa quando a lista não pode ser carregada', async () => {
    const page = await openPage('/');

    page.server
      .expectOne('/api/internal/events')
      .flush({ error: 'internal_error' }, { status: 500, statusText: 'Erro' });
    await page.settle();

    expect(page.text()).toContain('Algo deu errado. Tente de novo.');
    expect(page.text()).not.toContain('Nenhum registro');
  });
});

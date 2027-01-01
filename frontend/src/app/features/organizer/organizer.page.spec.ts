import { organizer } from '../../testing/accounts';
import { draft } from '../../testing/events';
import { openPage } from '../../testing/page';

describe('lista do organizador', () => {
  it('mostra cada evento com a situação e leva à criação e à gestão', async () => {
    const page = await openPage('/organizer', organizer);

    page.server.expectOne('/api/internal/organizer/events').flush(
      (['DRAFT', 'PUBLISHED', 'CANCELLED'] as const).map((status) => ({
        id: `id-${status}`,
        name: draft.name,
        startsAt: draft.startsAt,
        status,
      })),
    );
    await page.settle();

    expect(page.headings()).toEqual(['Área de organizador']);
    const date = '06/02/2027, 14:00';
    expect(page.rows()).toEqual([
      ['Evento', 'Data e hora', 'Situação', ''],
      [draft.name, date, 'rascunho', 'Gerenciar'],
      [draft.name, date, 'publicado', 'Gerenciar'],
      [draft.name, date, 'cancelado', 'Gerenciar'],
    ]);
    expect(page.linksTo('Gerenciar')).toEqual([
      '/organizer/events/id-DRAFT',
      '/organizer/events/id-PUBLISHED',
      '/organizer/events/id-CANCELLED',
    ]);
    expect(page.linksTo('Criar evento')).toEqual(['/organizer/events/new']);
    page.server.verify();
  });

  it('mostra uma única linha quando não há eventos, só depois da resposta', async () => {
    const page = await openPage('/organizer', organizer);
    expect(page.text()).not.toContain('Nenhum registro');

    page.server.expectOne('/api/internal/organizer/events').flush([]);
    await page.settle();

    expect(page.rows()).toEqual([
      ['Evento', 'Data e hora', 'Situação', ''],
      ['Nenhum registro'],
    ]);
    expect(page.rowSpans()).toEqual([4]);
  });

  it('avisa quando a lista não pode ser carregada', async () => {
    const page = await openPage('/organizer', organizer);

    page.server
      .expectOne('/api/internal/organizer/events')
      .flush({ error: 'internal_error' }, { status: 500, statusText: 'Erro' });
    await page.settle();

    expect(page.text()).toContain('Algo deu errado. Tente de novo.');
    expect(page.text()).not.toContain('Nenhum registro');
  });
});

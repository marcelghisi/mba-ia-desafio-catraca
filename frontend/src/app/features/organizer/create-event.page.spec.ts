import { organizer } from '../../testing/accounts';
import { draft } from '../../testing/events';
import { openPage } from '../../testing/page';

describe('criação de evento', () => {
  const EVENTS = { method: 'POST', url: '/api/internal/organizer/events' };
  const typed = {
    name: 'Workshop de cerâmica',
    startsAt: '2027-02-06T14:00',
    venue: 'Ateliê Central',
    capacity: '4',
    priceCents: '80,00',
  };

  const create = async (values: Record<string, string>, status: number, body: object) => {
    const page = await openPage('/organizer/events/new', organizer);
    page.submit(values);
    const request = page.server.expectOne(EVENTS);
    request.flush(body, { status, statusText: 'Resposta' });
    await page.settle();
    return { page, sent: request.request.body };
  };

  it('envia os dados convertidos e vai para a gestão do evento', async () => {
    const { page, sent } = await create(typed, 201, draft);

    expect(sent).toEqual({ ...typed, capacity: 4, priceCents: 8000 });
    expect(page.path()).toBe(`/organizer/events/${draft.id}`);
  });

  it('mostra cada erro junto do próprio campo e mantém o que foi digitado', async () => {
    const { page, sent } = await create({ ...typed, name: '', capacity: '2,5' }, 422, {
      error: 'invalid_request',
      fields: [
        { field: 'name', code: 'required' },
        { field: 'startsAt', code: 'not_in_future' },
        { field: 'venue', code: 'too_long' },
        { field: 'capacity', code: 'malformed' },
        { field: 'priceCents', code: 'too_small' },
      ],
    });

    expect(sent.capacity).toBe('2,5');
    expect(page.path()).toBe('/organizer/events/new');
    expect(page.errorOf('name')).toBe('Informe o nome.');
    expect(page.errorOf('startsAt')).toBe('A data de início precisa estar no futuro.');
    expect(page.errorOf('venue')).toBe('Use até 200 caracteres.');
    expect(page.errorOf('capacity')).toBe('Informe um número inteiro a partir de 1.');
    expect(page.errorOf('priceCents')).toBe('Informe um preço maior que zero.');
    expect(page.valueOf('capacity')).toBe('2,5');
    expect(page.valueOf('priceCents')).toBe('80,00');
  });

  it.each([
    ['name', 'too_long', 'Use até 200 caracteres.'],
    ['name', 'malformed', 'Este texto tem caracteres que não podem ser usados.'],
    ['startsAt', 'required', 'Informe a data e a hora de início.'],
    ['startsAt', 'malformed', 'Informe uma data e uma hora válidas.'],
    ['venue', 'required', 'Informe o local.'],
    ['venue', 'malformed', 'Este texto tem caracteres que não podem ser usados.'],
    ['capacity', 'required', 'Informe um número inteiro a partir de 1.'],
    ['capacity', 'too_small', 'Informe um número inteiro a partir de 1.'],
    ['capacity', 'too_large', 'Use uma lotação de até 1.000.000.'],
    ['capacity', 'below_occupied', 'A lotação não pode ser menor que as vagas ocupadas.'],
    ['priceCents', 'required', 'Informe um preço maior que zero.'],
    ['priceCents', 'malformed', 'Informe o preço em reais, como 80,00.'],
    ['priceCents', 'too_large', 'Use um preço de até R$ 1.000.000,00.'],
  ])('traduz o erro de %s com código %s', async (field, code, message) => {
    const { page } = await create(typed, 422, {
      error: 'invalid_request',
      fields: [{ field, code }],
    });

    expect(page.errorOf(field)).toBe(message);
  });

  it('mostra o aviso geral em falha inesperada', async () => {
    const { page } = await create(typed, 500, { error: 'internal_error' });

    expect(page.text()).toContain('Algo deu errado. Tente de novo.');
    expect(page.valueOf('name')).toBe(typed.name);
  });
});

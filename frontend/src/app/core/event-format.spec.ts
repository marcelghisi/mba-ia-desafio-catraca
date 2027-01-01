import {
  dateInput,
  dateText,
  EVENT_STATUS,
  integerOrText,
  priceInput,
  priceText,
  priceTextToCents,
} from './event-format';

describe('formato dos dados do evento', () => {
  afterEach(() => vi.unstubAllEnvs());

  it('mostra a mesma hora de São Paulo em qualquer fuso do navegador', () => {
    vi.stubEnv('TZ', 'Asia/Tokyo');
    expect(new Date('2027-02-06T14:00:00-03:00').getHours()).toBe(2);

    expect(dateText('2027-02-06T14:00:00-03:00')).toBe('06/02/2027, 14:00');
    expect(dateInput('2027-02-06T14:00:00-03:00')).toBe('2027-02-06T14:00');
  });

  it.each([
    [8000, '80,00'],
    [1, '0,01'],
    [150050, '1.500,50'],
    [100_000_000, '1.000.000,00'],
  ])('mostra %i centavos em reais', (cents, text) => {
    expect(priceInput(cents)).toBe(text);
    expect(priceText(cents)).toBe(`R$\u00a0${text}`);
    expect(priceTextToCents(text)).toBe(cents);
  });

  it.each([
    ['80', 8000],
    ['80,5', 8050],
    ['80.50', 8050],
    ['1.500,00', 150000],
    ['1.500', 150000],
    [' 80,00 ', 8000],
    ['0,00', 0],
  ])('converte o preço %s', (text, cents) => {
    expect(priceTextToCents(text)).toBe(cents);
  });

  it.each(['abc', '', '80,123', '1.50,00', '1,500.00', '-1', 'R$ 80'])(
    'deixa o preço "%s" como está para o servidor apontar o erro',
    (text) => {
      expect(priceTextToCents(text)).toBe(text);
    },
  );

  it('converte só lotação inteira', () => {
    expect(integerOrText(' 10 ')).toBe(10);
    expect(integerOrText('0')).toBe(0);
    expect(integerOrText('-1')).toBe(-1);
    for (const text of ['2,5', '2.5', 'abc', '', '1e3']) expect(integerOrText(text)).toBe(text);
  });

  it('mantém inteiro o número grande demais, para o servidor dizer que passou do limite', () => {
    expect(integerOrText('9'.repeat(30))).toBe(Number.MAX_SAFE_INTEGER);
    expect(priceTextToCents('9'.repeat(30))).toBe(Number.MAX_SAFE_INTEGER);
  });

  it('usa as situações do brief', () => {
    expect(EVENT_STATUS.DRAFT).toEqual({ text: 'rascunho', tag: 'tag-pending' });
    expect(EVENT_STATUS.PUBLISHED).toEqual({ text: 'publicado', tag: 'tag-success' });
    expect(EVENT_STATUS.CANCELLED).toEqual({ text: 'cancelado', tag: 'tag-neutral' });
  });
});

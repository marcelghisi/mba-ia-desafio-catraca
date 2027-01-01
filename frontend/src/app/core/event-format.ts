import { components } from '../api/events.api';

export type EventStatus = components['schemas']['EventStatus'];

export const EVENT_STATUS: Record<EventStatus, { text: string; tag: string }> = {
  DRAFT: { text: 'rascunho', tag: 'tag-pending' },
  PUBLISHED: { text: 'publicado', tag: 'tag-success' },
  CANCELLED: { text: 'cancelado', tag: 'tag-neutral' },
};

/**
 * `2027-02-06T14:00:00-03:00` as `06/02/2027, 14:00`. The API already answers in São Paulo time, so the text is only
 * cut: going through Date would change it to the time zone of the browser.
 */
export function dateText(startsAt: string): string {
  const [date, time] = dateInput(startsAt).split('T');
  return `${date.split('-').reverse().join('/')}, ${time}`;
}

/** The same start as the value of a `datetime-local` field. */
export function dateInput(startsAt: string): string {
  return startsAt.slice(0, 'AAAA-MM-DDTHH:mm'.length);
}

export function priceText(cents: number): string {
  return `R$\u00a0${priceInput(cents)}`;
}

export function priceInput(cents: number): string {
  const reais = Math.floor(cents / 100)
    .toString()
    .replace(/\B(?=(\d{3})+$)/g, '.');
  return `${reais},${(cents % 100).toString().padStart(2, '0')}`;
}

/** Accepts `80`, `80,5`, `80.50` and `1.500,00`. Any other text goes as it is, for the server to point at the field. */
export function priceTextToCents(text: string): number | string {
  const typed = text.trim();
  const match =
    /^(\d+)(?:[.,](\d{1,2}))?$/.exec(typed) ?? /^(\d{1,3}(?:\.\d{3})+)(?:,(\d{1,2}))?$/.exec(typed);
  if (!match) return text;
  const [, reais, cents = ''] = match;
  return safeInteger(reais.replaceAll('.', '') + cents.padEnd(2, '0'));
}

/** Any text that is not an integer goes as it is, for the server to point at the field. */
export function integerOrText(text: string): number | string {
  const typed = text.trim();
  return /^-?\d+$/.test(typed) ? safeInteger(typed) : text;
}

/** Past this size JSON would carry an exponent, which the server does not read as an integer. */
function safeInteger(digits: string): number {
  return Math.min(Number(digits), Number.MAX_SAFE_INTEGER);
}

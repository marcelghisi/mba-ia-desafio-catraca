import { components } from '../api/tickets.api';

type TicketStatus = components['schemas']['TicketStatus'];

export const TICKET_STATUS: Record<TicketStatus, { text: string; tag: string }> = {
  PENDING: { text: 'pendente', tag: 'tag-pending' },
  CONFIRMED: { text: 'confirmado', tag: 'tag-success' },
  DECLINED: { text: 'recusado', tag: 'tag-danger' },
  CANCELLED: { text: 'cancelado', tag: 'tag-neutral' },
  REFUNDED: { text: 'estornado', tag: 'tag-info' },
};

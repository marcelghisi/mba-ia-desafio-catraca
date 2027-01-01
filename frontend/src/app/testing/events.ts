import { components } from '../api/events.api';

export const draft: components['schemas']['Event'] = {
  id: '7b0f6c1e-4a57-4f0e-9a55-2f4f8d7a1c33',
  name: 'Workshop de cerâmica',
  startsAt: '2027-02-06T14:00:00-03:00',
  venue: 'Ateliê Central',
  capacity: 4,
  priceCents: 8000,
  status: 'DRAFT',
};

import { components } from '../api/dashboard.api';

export const numbers: components['schemas']['Dashboard'] = {
  confirmed: 3,
  pending: 1,
  checkIns: 2,
  availableSeats: 6,
  revenueCents: 33000,
  refunded: 4,
};

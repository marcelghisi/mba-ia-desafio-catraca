import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { components } from '../../api/tickets.api';
import { UNEXPECTED_ERROR } from '../../core/messages';
import { RestrictedComponent } from '../../core/restricted.component';
import { TICKET_STATUS } from '../../core/ticket-status';

type Ticket = components['schemas']['Ticket'];

@Component({
  selector: 'app-my-tickets-page',
  imports: [RestrictedComponent],
  template: `
    @if (tickets(); as tickets) {
      <h1>Meus ingressos</h1>
      <table class="table">
        <thead>
          <tr>
            <th scope="col">Evento</th>
            <th scope="col">Status</th>
            <th scope="col">Código</th>
          </tr>
        </thead>
        <tbody>
          @for (ticket of tickets; track ticket.id) {
            <tr>
              <td>{{ ticket.eventName }}</td>
              <td class="nowrap">
                <span class="tag" [class]="status[ticket.status].tag">{{
                  status[ticket.status].text
                }}</span>
              </td>
              <td class="nowrap">{{ ticket.code }}</td>
            </tr>
          } @empty {
            <tr>
              <td colspan="3">Nenhum registro</td>
            </tr>
          }
        </tbody>
      </table>
    } @else if (restricted()) {
      <app-restricted area="participantes" />
    } @else if (error()) {
      <p class="notice notice-danger" role="alert">{{ error() }}</p>
    }
  `,
})
export class MyTicketsPage {
  protected readonly tickets = signal<Ticket[] | null>(null);
  protected readonly restricted = signal(false);
  protected readonly error = signal('');
  protected readonly status = TICKET_STATUS;

  constructor() {
    inject(HttpClient)
      .get<Ticket[]>('/api/internal/tickets')
      .subscribe({
        next: (tickets) => this.tickets.set(tickets),
        error: (failure: HttpErrorResponse) => {
          if (failure.status === 403) {
            this.restricted.set(true);
          } else if (failure.status !== 401) {
            this.error.set(UNEXPECTED_ERROR);
          }
        },
      });
  }
}

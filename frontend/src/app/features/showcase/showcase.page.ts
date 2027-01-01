import { HttpClient } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { components } from '../../api/events.api';
import { dateText, priceText } from '../../core/event-format';
import { UNEXPECTED_ERROR } from '../../core/messages';
import { SessionService } from '../../core/session.service';

type ShowcaseEvent = components['schemas']['ShowcaseEvent'];

@Component({
  selector: 'app-showcase-page',
  imports: [RouterLink],
  template: `
    <h1>Eventos</h1>
    @if (error()) {
      <p class="notice notice-danger" role="alert">{{ error() }}</p>
    }
    @if (events(); as events) {
      <table class="table">
        <thead>
          <tr>
            <th scope="col">Evento</th>
            <th scope="col">Data e hora</th>
            <th scope="col">Local</th>
            <th scope="col">Preço</th>
            <th scope="col">Vagas disponíveis</th>
            <td></td>
          </tr>
        </thead>
        <tbody>
          @for (event of events; track event.id) {
            <tr>
              <td>{{ event.name }}</td>
              <td class="nowrap">{{ dateText(event.startsAt) }}</td>
              <td>{{ event.venue }}</td>
              <td class="nowrap">{{ priceText(event.priceCents) }}</td>
              <td class="nowrap">{{ event.availableSeats }}</td>
              <td class="nowrap">
                @if (event.availableSeats <= 0) {
                  Ingressos esgotados
                } @else if (user()?.role !== 'ORGANIZER') {
                  <a class="button" [routerLink]="['/events', event.id, 'purchase']">Comprar</a>
                }
              </td>
            </tr>
          } @empty {
            <tr>
              <td colspan="6">Nenhum registro</td>
            </tr>
          }
        </tbody>
      </table>
    }
  `,
})
export class ShowcasePage {
  protected readonly user = inject(SessionService).user;
  protected readonly events = signal<ShowcaseEvent[] | null>(null);
  protected readonly error = signal('');
  protected readonly dateText = dateText;
  protected readonly priceText = priceText;

  constructor() {
    inject(HttpClient)
      .get<ShowcaseEvent[]>('/api/internal/events')
      .subscribe({
        next: (events) => this.events.set(events),
        error: () => this.error.set(UNEXPECTED_ERROR),
      });
  }
}

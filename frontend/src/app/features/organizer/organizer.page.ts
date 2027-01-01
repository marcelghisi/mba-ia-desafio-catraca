import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { components } from '../../api/events.api';
import { dateText, EVENT_STATUS } from '../../core/event-format';
import { UNEXPECTED_ERROR } from '../../core/messages';
import { RestrictedComponent } from '../../core/restricted.component';

type EventSummary = components['schemas']['EventSummary'];

@Component({
  selector: 'app-organizer-page',
  imports: [RestrictedComponent, RouterLink],
  template: `
    @if (events(); as events) {
      <div class="title-row">
        <h1>Área de organizador</h1>
        <a class="button" routerLink="/organizer/events/new">Criar evento</a>
      </div>
      <table class="table">
        <thead>
          <tr>
            <th scope="col">Evento</th>
            <th scope="col">Data e hora</th>
            <th scope="col">Situação</th>
            <td></td>
          </tr>
        </thead>
        <tbody>
          @for (event of events; track event.id) {
            <tr>
              <td>{{ event.name }}</td>
              <td class="nowrap">{{ dateText(event.startsAt) }}</td>
              <td class="nowrap">
                <span class="tag" [class]="status[event.status].tag">{{
                  status[event.status].text
                }}</span>
              </td>
              <td class="nowrap">
                <a [routerLink]="['/organizer/events', event.id]">Gerenciar</a>
              </td>
            </tr>
          } @empty {
            <tr>
              <td colspan="4">Nenhum registro</td>
            </tr>
          }
        </tbody>
      </table>
    } @else if (restricted()) {
      <app-restricted area="organizadores" />
    } @else if (error()) {
      <p class="notice notice-danger" role="alert">{{ error() }}</p>
    }
  `,
})
export class OrganizerPage {
  protected readonly events = signal<EventSummary[] | null>(null);
  protected readonly restricted = signal(false);
  protected readonly error = signal('');
  protected readonly dateText = dateText;
  protected readonly status = EVENT_STATUS;

  constructor() {
    inject(HttpClient)
      .get<EventSummary[]>('/api/internal/organizer/events')
      .subscribe({
        next: (events) => this.events.set(events),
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

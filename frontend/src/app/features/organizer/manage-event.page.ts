import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Component, inject, signal, viewChild } from '@angular/core';
import { ActivatedRoute } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { components } from '../../api/events.api';
import { dateText, EVENT_STATUS, priceInput } from '../../core/event-format';
import { UNEXPECTED_ERROR } from '../../core/messages';
import { RestrictedComponent } from '../../core/restricted.component';
import { CancelEventComponent } from './cancel-event.component';
import { CheckInComponent } from './check-in.component';
import { DashboardComponent } from './dashboard.component';
import { EventFormComponent, TypedEvent } from './event-form.component';

type Event = components['schemas']['Event'];

@Component({
  selector: 'app-manage-event-page',
  imports: [
    CancelEventComponent,
    CheckInComponent,
    DashboardComponent,
    EventFormComponent,
    RestrictedComponent,
  ],
  template: `
    @if (refusal() === 'restricted') {
      <app-restricted area="organizadores" />
    } @else if (refusal() === 'not-found') {
      <p class="notice notice-danger" role="alert">Evento não encontrado.</p>
    } @else {
      @if (error()) {
        <p class="notice notice-danger" role="alert">{{ error() }}</p>
      }
      @if (event(); as event) {
        <div class="title-row">
          <div class="title-with-tag">
            <h1>{{ event.name }}</h1>
            <span class="tag" [class]="status[event.status].tag">{{
              status[event.status].text
            }}</span>
          </div>
          @if (event.status === 'DRAFT') {
            <button class="button" type="button" [disabled]="publishing()" (click)="publish()">
              Publicar
            </button>
          }
        </div>
        <app-dashboard [eventId]="event.id" [refused]="refused" />
        <div class="columns">
          @if (event.status === 'CANCELLED') {
            <section class="panel">
              <h2>Dados do evento</h2>
              <dl class="details">
                <div>
                  <dt>Nome</dt>
                  <dd>{{ event.name }}</dd>
                </div>
                <div>
                  <dt>Data e hora de início</dt>
                  <dd>{{ dateText(event.startsAt) }}</dd>
                </div>
                <div>
                  <dt>Local</dt>
                  <dd>{{ event.venue }}</dd>
                </div>
                <div>
                  <dt>Lotação</dt>
                  <dd>{{ event.capacity }}</dd>
                </div>
                <div>
                  <dt>Preço (R$)</dt>
                  <dd>{{ priceInput(event.priceCents) }}</dd>
                </div>
              </dl>
            </section>
          } @else {
            <section class="panel">
              <h2>Editar evento</h2>
              <app-event-form action="Salvar" [event]="event" [send]="save" />
              <!-- Always in the page, so that screen readers announce the text when it comes in. -->
              <div role="status">
                @if (saved()) {
                  <p class="notice notice-success">Alterações salvas.</p>
                }
              </div>
            </section>
          }
          <div class="column">
            @if (event.status !== 'DRAFT') {
              <app-check-in
                [eventId]="event.id"
                [cancelled]="event.status === 'CANCELLED'"
                [refused]="refused"
                (answered)="refreshDashboard()"
              />
            }
            @if (event.status === 'PUBLISHED') {
              <app-cancel-event [cancelling]="cancelling()" (requested)="cancel()" />
            }
          </div>
        </div>
      }
    }
  `,
})
export class ManageEventPage {
  private readonly http = inject(HttpClient);
  private readonly url = `/api/internal/organizer/events/${encodeURIComponent(
    inject(ActivatedRoute).snapshot.paramMap.get('id')!,
  )}`;

  private readonly dashboard = viewChild(DashboardComponent);

  protected readonly event = signal<Event | null>(null);
  protected readonly refusal = signal<'restricted' | 'not-found' | null>(null);
  protected readonly error = signal('');
  protected readonly publishing = signal(false);
  protected readonly cancelling = signal(false);
  protected readonly saved = signal(false);
  protected readonly dateText = dateText;
  protected readonly priceInput = priceInput;
  protected readonly status = EVENT_STATUS;

  constructor() {
    this.load();
  }

  protected async publish(): Promise<void> {
    if (this.publishing()) return;
    this.publishing.set(true);
    this.error.set('');
    this.saved.set(false);
    try {
      this.show(await firstValueFrom(this.http.post<Event>(`${this.url}/publication`, null)));
    } catch (failure) {
      if (!(await this.refused(failure))) this.error.set(UNEXPECTED_ERROR);
    } finally {
      this.publishing.set(false);
    }
  }

  protected async cancel(): Promise<void> {
    if (this.cancelling()) return;
    this.cancelling.set(true);
    this.error.set('');
    this.saved.set(false);
    try {
      this.show(await firstValueFrom(this.http.post<Event>(`${this.url}/cancellation`, null)));
    } catch (failure) {
      if (!(await this.refused(failure))) {
        this.error.set('Não foi possível cancelar o evento. Tente de novo.');
      }
    } finally {
      this.cancelling.set(false);
    }
  }

  protected readonly save = async (typed: TypedEvent): Promise<Event | null> => {
    this.error.set('');
    this.saved.set(false);
    try {
      const stored = await firstValueFrom(this.http.put<Event>(this.url, typed));
      this.show(stored);
      this.saved.set(true);
      return stored;
    } catch (failure) {
      if (await this.refused(failure)) return null;
      throw failure;
    }
  };

  protected refreshDashboard(): void {
    this.dashboard()?.refresh();
  }

  /** The dashboard searches by itself when it comes in; from then on, each new state of the event asks it again. */
  private show(event: Event): void {
    this.event.set(event);
    this.refreshDashboard();
  }

  private async load(): Promise<void> {
    try {
      this.show(await firstValueFrom(this.http.get<Event>(this.url)));
    } catch (failure) {
      if (!(await this.refused(failure))) this.error.set(UNEXPECTED_ERROR);
    }
  }

  /** Deals with the answers that change the whole page; false for the ones left to who asked. */
  protected readonly refused = async (failure: unknown): Promise<boolean> => {
    switch (failure instanceof HttpErrorResponse ? failure.status : 0) {
      case 401: // The interceptor is already on the way to the login.
        return true;
      case 403:
        this.refusal.set('restricted');
        return true;
      case 404:
        this.refusal.set('not-found');
        return true;
      case 409: // Cancelled in the meantime.
        await this.load();
        return true;
      default:
        return false;
    }
  };
}

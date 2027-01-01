import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule } from '@angular/forms';
import { ActivatedRoute, Router } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { components } from '../../api/events.api';
import { dateText, priceText } from '../../core/event-format';
import { UNEXPECTED_ERROR } from '../../core/messages';
import { RestrictedComponent } from '../../core/restricted.component';

type ShowcaseEvent = components['schemas']['ShowcaseEvent'];

@Component({
  selector: 'app-purchase-page',
  imports: [ReactiveFormsModule, RestrictedComponent],
  template: `
    @if (refusal() === 'restricted') {
      <app-restricted area="participantes" />
    } @else if (refusal() === 'not-available') {
      <p class="notice notice-danger" role="alert">Evento não disponível para compra.</p>
    } @else if (event(); as event) {
      <form class="form-panel" [formGroup]="form" (ngSubmit)="submit()" novalidate>
        <h1>Comprar ingresso</h1>
        <div class="event-summary">
          <p>{{ event.name }}</p>
          <p class="small muted">{{ dateText(event.startsAt) }}, {{ event.venue }}</p>
          <p class="small">{{ priceText(event.priceCents) }}</p>
        </div>
        @if (soldOut()) {
          <p class="notice notice-danger" role="alert">Ingressos esgotados</p>
        } @else {
          @if (error()) {
            <p class="notice notice-danger" role="alert">{{ error() }}</p>
          }
          <div class="field">
            <label for="cardNumber">Número do cartão</label>
            <input
              id="cardNumber"
              type="text"
              inputmode="numeric"
              autocomplete="off"
              formControlName="cardNumber"
              [attr.aria-invalid]="invalidCard() ? true : null"
              [attr.aria-describedby]="invalidCard() ? 'cardNumber-error' : null"
            />
            @if (invalidCard()) {
              <p class="field-error" role="alert" id="cardNumber-error">
                Informe os 16 dígitos do cartão.
              </p>
            }
          </div>
          <button class="button" type="submit" [disabled]="sending()">Comprar</button>
        }
      </form>
    } @else if (error()) {
      <p class="notice notice-danger" role="alert">{{ error() }}</p>
    }
  `,
})
export class PurchasePage {
  private readonly http = inject(HttpClient);
  private readonly router = inject(Router);
  private readonly id = inject(ActivatedRoute).snapshot.paramMap.get('id')!;

  protected readonly form = new FormGroup({
    cardNumber: new FormControl('', { nonNullable: true }),
  });
  protected readonly event = signal<ShowcaseEvent | null>(null);
  protected readonly refusal = signal<'restricted' | 'not-available' | null>(null);
  protected readonly soldOut = signal(false);
  protected readonly invalidCard = signal(false);
  protected readonly error = signal('');
  protected readonly sending = signal(false);
  protected readonly dateText = dateText;
  protected readonly priceText = priceText;

  constructor() {
    this.load();
  }

  /** The button stays disabled until the answer, so that a double click does not buy two tickets. */
  protected async submit(): Promise<void> {
    if (this.sending()) return;
    this.sending.set(true);
    this.error.set('');
    this.invalidCard.set(false);
    try {
      await firstValueFrom(
        this.http.post(
          `/api/internal/events/${encodeURIComponent(this.id)}/purchases`,
          this.form.getRawValue(),
        ),
      );
      await this.router.navigateByUrl('/tickets');
    } catch (failure) {
      this.show(failure);
    } finally {
      this.sending.set(false);
    }
  }

  private async load(): Promise<void> {
    try {
      const events = await firstValueFrom(this.http.get<ShowcaseEvent[]>('/api/internal/events'));
      const event = events.find((each) => each.id === this.id);
      if (event) {
        this.event.set(event);
        this.soldOut.set(event.availableSeats <= 0);
      } else {
        this.refusal.set('not-available');
      }
    } catch {
      this.error.set(UNEXPECTED_ERROR);
    }
  }

  private show(failure: unknown): void {
    switch (failure instanceof HttpErrorResponse ? failure.status : 0) {
      case 401: // The interceptor is already on the way to the login.
        break;
      case 403:
        this.refusal.set('restricted');
        break;
      case 404:
        this.refusal.set('not-available');
        break;
      case 409:
        this.soldOut.set(true);
        break;
      case 422:
        this.invalidCard.set(true);
        break;
      default:
        this.error.set(UNEXPECTED_ERROR);
    }
  }
}

import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Component, inject, input, output, signal } from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule } from '@angular/forms';
import { firstValueFrom } from 'rxjs';
import { components } from '../../api/check-in.api';
import { UNEXPECTED_ERROR } from '../../core/messages';

type CheckInResult = components['schemas']['CheckInResult'];

const MESSAGES: Record<CheckInResult, string> = {
  INVALID_TICKET: 'Ingresso inválido para este evento',
  EVENT_CANCELLED: 'Evento cancelado',
  NOT_CONFIRMED: 'Ingresso não confirmado',
  ALREADY_USED: 'Ingresso já utilizado',
  ADMITTED: 'Entrada liberada',
};

@Component({
  selector: 'app-check-in',
  imports: [ReactiveFormsModule],
  template: `
    <section class="panel">
      <h2>Check-in</h2>
      @if (cancelled()) {
        <p class="notice notice-danger">{{ messages.EVENT_CANCELLED }}</p>
      } @else {
        <form class="form" [formGroup]="form" (ngSubmit)="submit()" novalidate>
          @if (error()) {
            <p class="notice notice-danger" role="alert">{{ error() }}</p>
          }
          <div class="field">
            <label for="code">Código do ingresso</label>
            <input
              id="code"
              type="text"
              autocomplete="off"
              formControlName="code"
              [attr.aria-invalid]="invalidCode() ? true : null"
              [attr.aria-describedby]="invalidCode() ? 'code-error' : null"
            />
            @if (invalidCode()) {
              <p class="field-error" role="alert" id="code-error">Informe o código do ingresso.</p>
            }
          </div>
          <div>
            <button class="button" type="submit" [disabled]="sending()">Fazer check-in</button>
          </div>
        </form>
        <!-- Always in the page, so that screen readers announce the text when it comes in. -->
        <div role="status">
          @if (result(); as result) {
            <p
              class="notice"
              [class]="result === 'ADMITTED' ? 'notice-success' : 'notice-danger'"
            >
              {{ messages[result] }}
            </p>
          }
        </div>
      }
    </section>
  `,
})
export class CheckInComponent {
  private readonly http = inject(HttpClient);

  readonly eventId = input.required<string>();
  readonly cancelled = input.required<boolean>();
  /** Deals with the failures that change the whole page; false for the ones left to show here. */
  readonly refused = input.required<(failure: unknown) => Promise<boolean>>();

  /** Any result, not only an entry: "Ingresso já utilizado" may come from an entry made in another tab. */
  readonly answered = output<void>();

  protected readonly form = new FormGroup({ code: new FormControl('', { nonNullable: true }) });
  protected readonly result = signal<CheckInResult | null>(null);
  protected readonly invalidCode = signal(false);
  protected readonly error = signal('');
  protected readonly sending = signal(false);
  protected readonly messages = MESSAGES;

  /** Only one at a time: a second request would replace "Entrada liberada" with "Ingresso já utilizado". */
  protected async submit(): Promise<void> {
    if (this.sending()) return;
    this.sending.set(true);
    this.result.set(null);
    this.invalidCode.set(false);
    this.error.set('');
    try {
      const outcome = await firstValueFrom(
        this.http.post<components['schemas']['CheckInOutcome']>(
          `/api/internal/organizer/events/${encodeURIComponent(this.eventId())}/check-ins`,
          this.form.getRawValue(),
        ),
      );
      this.result.set(outcome.result);
      this.answered.emit();
    } catch (failure) {
      if (failure instanceof HttpErrorResponse && failure.status === 422) {
        this.invalidCode.set(true);
      } else if (!(await this.refused()(failure))) {
        this.error.set(UNEXPECTED_ERROR);
      }
    } finally {
      this.sending.set(false);
    }
  }
}

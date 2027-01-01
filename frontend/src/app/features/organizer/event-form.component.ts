import { HttpErrorResponse } from '@angular/common/http';
import { Component, inject, input, OnInit, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule } from '@angular/forms';
import { components } from '../../api/events.api';
import { dateInput, integerOrText, priceInput, priceTextToCents } from '../../core/event-format';
import { UNEXPECTED_ERROR } from '../../core/messages';

type Event = components['schemas']['Event'];
type FieldError = components['schemas']['FieldError'];
type Field = keyof components['schemas']['EventDetails'];

/** What is sent to create or edit an event. A number that could not be read goes as the text that was typed. */
export type TypedEvent = Record<Field, string | number>;

const TEXT_MESSAGES = {
  malformed: 'Este texto tem caracteres que não podem ser usados.',
  too_long: 'Use até 200 caracteres.',
};
const INVALID_CAPACITY = 'Informe um número inteiro a partir de 1.';
const INVALID_PRICE = 'Informe um preço maior que zero.';

const MESSAGES: Record<Field, Partial<Record<FieldError['code'], string>>> = {
  name: { ...TEXT_MESSAGES, required: 'Informe o nome.' },
  startsAt: {
    required: 'Informe a data e a hora de início.',
    malformed: 'Informe uma data e uma hora válidas.',
    not_in_future: 'A data de início precisa estar no futuro.',
  },
  venue: { ...TEXT_MESSAGES, required: 'Informe o local.' },
  capacity: {
    required: INVALID_CAPACITY,
    malformed: INVALID_CAPACITY,
    too_small: INVALID_CAPACITY,
    too_large: 'Use uma lotação de até 1.000.000.',
    below_occupied: 'A lotação não pode ser menor que as vagas ocupadas.',
  },
  priceCents: {
    required: INVALID_PRICE,
    malformed: 'Informe o preço em reais, como 80,00.',
    too_small: INVALID_PRICE,
    too_large: 'Use um preço de até R$ 1.000.000,00.',
  },
};

/** The rules live in the server; the form only shows what it answers for each field. */
@Component({
  selector: 'app-event-form',
  imports: [ReactiveFormsModule],
  template: `
    <form class="form" [formGroup]="form" (ngSubmit)="submit()" novalidate>
      @if (error()) {
        <p class="notice notice-danger" role="alert">{{ error() }}</p>
      }
      @for (field of fields; track field.id) {
        <div class="field">
          <label [for]="field.id">{{ field.label }}</label>
          <input
            [id]="field.id"
            [type]="field.type"
            autocomplete="off"
            [formControlName]="field.id"
            [attr.aria-invalid]="errors()[field.id] ? true : null"
            [attr.aria-describedby]="errors()[field.id] ? field.id + '-error' : null"
          />
          @if (errors()[field.id]; as message) {
            <p class="field-error" role="alert" [id]="field.id + '-error'">{{ message }}</p>
          }
        </div>
      }
      <div>
        <button class="button" type="submit" [disabled]="sending()">{{ action() }}</button>
      </div>
    </form>
  `,
})
export class EventFormComponent implements OnInit {
  /** Only fills in the fields at the start; what is typed later is never replaced by a change here. */
  readonly event = input<Event | null>(null);
  readonly action = input.required<string>();
  /** Sends what was typed. Gives back the event as stored, or null when there is nothing left to show here. */
  readonly send = input.required<(typed: TypedEvent) => Promise<Event | null>>();

  /** Capacity and price are text so that an invalid value reaches the server, which says what is wrong. */
  protected readonly fields: { id: Field; label: string; type: string }[] = [
    { id: 'name', label: 'Nome', type: 'text' },
    { id: 'startsAt', label: 'Data e hora de início', type: 'datetime-local' },
    { id: 'venue', label: 'Local', type: 'text' },
    { id: 'capacity', label: 'Lotação', type: 'text' },
    { id: 'priceCents', label: 'Preço (R$)', type: 'text' },
  ];
  protected readonly form = inject(NonNullableFormBuilder).group({
    name: '',
    startsAt: '',
    venue: '',
    capacity: '',
    priceCents: '',
  });
  protected readonly sending = signal(false);
  protected readonly error = signal('');
  protected readonly errors = signal<Partial<Record<Field, string>>>({});

  ngOnInit(): void {
    this.fill(this.event());
  }

  protected async submit(): Promise<void> {
    if (this.sending()) return;
    this.sending.set(true);
    this.error.set('');
    this.errors.set({});
    try {
      const typed = this.form.getRawValue();
      const stored = await this.send()({
        ...typed,
        capacity: integerOrText(typed.capacity),
        priceCents: priceTextToCents(typed.priceCents),
      });
      this.fill(stored);
    } catch (failure) {
      this.show(failure);
    } finally {
      this.sending.set(false);
    }
  }

  private fill(event: Event | null): void {
    if (!event) return;
    this.form.setValue({
      name: event.name,
      startsAt: dateInput(event.startsAt),
      venue: event.venue,
      capacity: `${event.capacity}`,
      priceCents: priceInput(event.priceCents),
    });
  }

  private show(failure: unknown): void {
    const body = failure instanceof HttpErrorResponse ? failure.error : null;
    if (body?.error === 'invalid_request' && body.fields) {
      const invalid = body.fields as FieldError[];
      this.errors.set(
        Object.fromEntries(
          invalid.map(({ field, code }) => [field, MESSAGES[field as Field][code]]),
        ),
      );
    } else {
      this.error.set(UNEXPECTED_ERROR);
    }
  }
}

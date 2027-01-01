import { Component, input, output } from '@angular/core';

/** Only asks for the cancellation; the page sends it, because the answer changes the whole page. */
@Component({
  selector: 'app-cancel-event',
  template: `
    <section class="panel">
      <h2>Cancelar evento</h2>
      <p>O cancelamento é irreversível.</p>
      <div>
        <button
          class="button-secondary"
          type="button"
          [disabled]="cancelling()"
          (click)="requested.emit()"
        >
          Cancelar evento
        </button>
      </div>
    </section>
  `,
})
export class CancelEventComponent {
  readonly cancelling = input.required<boolean>();
  readonly requested = output<void>();
}

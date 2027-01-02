import { HttpClient } from '@angular/common/http';
import { Component, inject, input, OnDestroy, OnInit, signal } from '@angular/core';
import { Subscription } from 'rxjs';
import { components } from '../../api/dashboard.api';
import { priceText } from '../../core/event-format';
import { UNEXPECTED_ERROR } from '../../core/messages';

type Dashboard = components['schemas']['Dashboard'];

@Component({
  selector: 'app-dashboard',
  template: `
    @if (error()) {
      <p class="notice notice-danger" role="alert">{{ error() }}</p>
    }
    @if (numbers(); as numbers) {
      <dl class="dashboard">
        <div>
          <dt>Confirmados</dt>
          <dd>{{ numbers.confirmed }}</dd>
        </div>
        <div>
          <dt>Pendentes</dt>
          <dd>{{ numbers.pending }}</dd>
        </div>
        <div>
          <dt>Check-ins</dt>
          <dd>{{ numbers.checkIns }}</dd>
        </div>
        <div>
          <dt>Vagas disponíveis</dt>
          <dd>{{ numbers.availableSeats }}</dd>
        </div>
        <div>
          <dt>Receita</dt>
          <dd>{{ priceText(numbers.revenueCents) }}</dd>
        </div>
        <div>
          <dt>Estornados</dt>
          <dd>{{ numbers.refunded }}</dd>
        </div>
      </dl>
    }
  `,
})
export class DashboardComponent implements OnInit, OnDestroy {
  private readonly http = inject(HttpClient);
  private search?: Subscription;

  readonly eventId = input.required<string>();
  /** Deals with the failures that change the whole page; false for the ones left to show here. */
  readonly refused = input.required<(failure: unknown) => Promise<boolean>>();

  protected readonly numbers = signal<Dashboard | null>(null);
  protected readonly error = signal('');
  protected readonly priceText = priceText;

  ngOnInit(): void {
    this.refresh();
  }

  ngOnDestroy(): void {
    this.search?.unsubscribe();
  }

  /**
   * Keeps the current numbers until the answer. Only the last search counts: a late answer would bring back the numbers
   * from before a cancellation.
   */
  refresh(): void {
    this.search?.unsubscribe();
    this.search = this.http
      .get<Dashboard>(`/api/internal/organizer/events/${encodeURIComponent(this.eventId())}/dashboard`)
      .subscribe({
        next: (numbers) => {
          this.error.set('');
          this.numbers.set(numbers);
        },
        error: (failure) => this.fail(failure),
      });
  }

  private async fail(failure: unknown): Promise<void> {
    if (await this.refused()(failure)) return;
    this.numbers.set(null);
    this.error.set(UNEXPECTED_ERROR);
  }
}
